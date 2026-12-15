import {test} from 'node:test';
import assert from 'node:assert/strict';
import worker from '../cloudflare-worker/src/index.js';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
const db=new DatabaseSync(':memory:');
db.exec(readFileSync(new URL('../cloudflare-worker/migrations/0001_init.sql',import.meta.url),'utf8'));
db.prepare("INSERT INTO transactions(id,amount,direction,observed_at) VALUES(?,?,?,?)").run('b'.repeat(64),123,'OUT','2026-12-15T00:00:00Z');
db.exec(readFileSync(new URL('../cloudflare-worker/migrations/0002_description.sql',import.meta.url),'utf8'));
assert.equal(db.prepare("SELECT description FROM transactions WHERE id=?").get('b'.repeat(64)).description,null);
db.exec(readFileSync(new URL('../cloudflare-worker/migrations/0003_provider.sql',import.meta.url),'utf8'));
assert.equal(db.prepare("SELECT provider FROM transactions WHERE id=?").get('b'.repeat(64)).provider,null);
const oldId = 'b'.repeat(64);
db.prepare("UPDATE transactions SET description=?, provider=? WHERE id=?").run('Mẫu cũ', 'vcb_digibank', oldId);
const oldRow = db.prepare("SELECT * FROM transactions WHERE id=?").get(oldId);
db.exec(readFileSync(new URL('../cloudflare-worker/migrations/0004_full_description.sql',import.meta.url),'utf8'));
assert.deepEqual(db.prepare("SELECT * FROM transactions WHERE id=?").get(oldId), oldRow);
db.exec("CREATE TABLE d1_migrations(name TEXT); INSERT INTO d1_migrations VALUES ('0004_full_description.sql')");
const env = {
 BANK_API_KEY:'test-write-key-not-a-real-secret', BANK_READ_KEY:'test-read-key-not-a-real-secret',
 DB: {
   prepare(sql) {
     let args = [];
     return {
       bind(...values) { args = values; return this; },
       run() { return {meta:{changes:Number(db.prepare(sql).run(...args).changes)}}; },
       all() { return {results:db.prepare(sql).all(...args)}; }
     };
   },
   batch(statements) {
     db.exec("BEGIN");
     try {
       const results = statements.map(statement => statement.run());
       db.exec("COMMIT");
       return results;
     } catch (error) {
       db.exec("ROLLBACK");
       throw error;
     }
   }
 }
};
const valid={transactionNumber:'a'.repeat(64),amount:20000,type:'IN',currency:'VND',transactionDate:'2026-12-15T12:00:00Z'};
const req=(method,body,key=env.BANK_API_KEY,suffix='')=>worker.fetch(new Request('https://example.test/api/transactions'+suffix,{method,headers:{'X-API-Key':key,'Content-Type':'application/json'},...(body===undefined?{}:{body:JSON.stringify(body)})}),env);
test('create and deduplicate',async()=>{assert.equal((await req('POST',valid)).status,201);assert.equal((await req('POST',valid)).status,200)});
test('reject unknown fields and invalid data',async()=>{for(const x of [{...valid,rawText:'synthetic'},{...valid,amount:-1},{...valid,type:'bad'},{...valid,amount:1.5},{...valid,currency:'USD'}])assert.equal((await req('POST',x)).status,422)});
test('separate keys and no query key',async()=>{assert.equal((await req('GET')).status,401);assert.equal((await req('POST',valid,env.BANK_READ_KEY)).status,401);assert.equal((await req('GET',undefined,'','?key='+env.BANK_READ_KEY)).status,401)});
test('filter and delete confirmation',async()=>{const r=await req('GET',undefined,env.BANK_READ_KEY,'?type=IN');assert.equal(r.status,200);assert.equal((await r.json()).data.length,1);assert.equal((await req('DELETE',undefined,env.BANK_READ_KEY)).status,400);assert.equal((await req('DELETE',undefined,env.BANK_READ_KEY,'?confirm=delete-all')).status,200);assert.equal((await (await req('GET',undefined,env.BANK_READ_KEY)).json()).data.length,0)});
test('size limit',async()=>{assert.equal((await req('POST',{data:'a'.repeat(8300)})).status,413)});

test('fails closed if keys are missing or identical',async()=>{for(const bad of [{...env,BANK_READ_KEY:''},{...env,BANK_READ_KEY:env.BANK_API_KEY}]){const r=await worker.fetch(new Request('https://example.test/api/transactions',{headers:{'X-API-Key':env.BANK_API_KEY}}),bad);assert.equal(r.status,503)}});

test('optional memo, migration preserves older rows and rejects sensitive content',async()=>{
 const sample={...valid,transactionNumber:'c'.repeat(64),description:'Thanh toán đơn hàng DH001'};
 assert.equal((await req('POST',sample)).status,201);
 const data=(await (await req('GET',undefined,env.BANK_READ_KEY)).json()).data;
 assert.equal(data.find(x=>x.transactionNumber===sample.transactionNumber).description,sample.description);
 assert.equal((await req('POST',{...sample,description:'OTP 123456'})).status,422);
 assert.equal((await req('POST',{...sample,description:'so tai khoan 123456789'})).status,422);
 assert.equal((await req('POST',{...sample,description:'a'.repeat(513)})).status,422);
 assert.equal((await req('POST',{...sample,sourceLabel:'bank'})).status,422);
});

test('health checks write key and schema, no records written',async()=>{
 const check=(key)=>worker.fetch(new Request('https://example.test/api/health',{headers:{'X-API-Key':key}}),env);
 const before=db.prepare('SELECT COUNT(*) AS n FROM transactions').get().n;
 assert.equal((await check(env.BANK_READ_KEY)).status,401);
 assert.deepEqual(await (await check(env.BANK_API_KEY)).json(),{status:'ok',schema:251});
 assert.equal(db.prepare('SELECT COUNT(*) AS n FROM transactions').get().n,before);
});
test('catalogue provider only, old payload and memo remain compatible',async()=>{
 const sample={...valid,transactionNumber:'d'.repeat(64),provider:'tpbank_mobile',description:'TEST Don hang'};
 assert.equal((await req('POST',sample)).status,201);
 assert.equal((await req('POST',{...sample,provider:'arbitrary person'})).status,422);
 const data=(await (await req('GET',undefined,env.BANK_READ_KEY)).json()).data;
 const row=data.find(x=>x.transactionNumber===sample.transactionNumber);
 assert.equal(row.provider,'tpbank_mobile');assert.equal(row.currency,'VND');assert.equal(row.description,'TEST Don hang');
});

test('preserve all 512 Unicode code points, spacing and punctuation in D1', async () => {
 const prefix = 'Đơn DH000012345678: Lê  Hà | đợt 2; (OK)!\nGhi thêm ';
 const description = prefix + '🌷'.repeat(512 - [...prefix].length);
 const tx = {...valid, transactionNumber:'e'.repeat(64), description};
 assert.equal((await req('POST', tx)).status, 201);
 assert.equal(db.prepare('SELECT description FROM transactions WHERE id=?').get(tx.transactionNumber).description, description);
 assert.equal((await req('POST', {...tx, description: description + 'a'})).status, 422);
 assert.throws(() => db.prepare('UPDATE transactions SET description=? WHERE id=?').run(description + 'a', tx.transactionNumber));
 for (const memo of ['mật khẩu: abc', 'Mã PIN1234', 'Mã xác nhận 123456', 'TK: 0123456789', 'SD: 900000', 'a\u0000b']) {
   assert.equal((await req('POST', {...tx, description:memo})).status, 422);
 }
});

test('retries fill only missing fields on the matching transaction', async () => {
 const tx = {...valid, transactionNumber:'f'.repeat(64)};
 const post = async (body, suffix='') => (await req('POST', body, env.BANK_API_KEY, suffix)).json();
 assert.equal((await post(tx)).messageStatus, 'created');
 assert.equal((await post({...tx, description:'sai', amount:tx.amount+1})).messageStatus, 'duplicate_ignored');
 assert.equal((await post({...tx, description:'Đơn 12345678.'})).messageStatus, 'enriched');
 assert.equal((await post({...tx, description:'khác', provider:'vcb_digibank'}, '/enrich')).messageStatus, 'enriched');
 assert.equal((await post({...tx, provider:'tpbank_mobile'}, '/enrich')).messageStatus, 'duplicate_ignored');
 const row = db.prepare("SELECT * FROM transactions WHERE id=?").get(tx.transactionNumber);
 assert.equal(row.description, 'Đơn 12345678.');
 assert.equal(row.provider, 'vcb_digibank');
 const absent = {...tx, transactionNumber:'1'.repeat(64), description:'Đơn đã xóa'};
 assert.equal((await req('POST', absent, env.BANK_READ_KEY, '/enrich')).status, 401);
 assert.equal((await post(absent, '/enrich')).messageStatus, 'duplicate_ignored');
 assert.equal(db.prepare("SELECT * FROM transactions WHERE id=?").get(absent.transactionNumber), undefined);
});

test('additional Vietnamese bank and wallet IDs can sync without a source label', async () => {
 for (const provider of ['co_opbank_mobile_banking', 'vbsp_smartbanking', 'ivb_mobile_banking', 'pb_engage_vn',
                         'vtc_pay', 'mobifone_money', 'vi_appota', 'vi_ngan_luong', 'vetc', 'vi_gpay']) {
   assert.ok((await req('POST',{...valid,provider})).ok, provider);
 }
 assert.equal((await req('POST',{...valid, provider:'example.new.wallet'})).status,422);
});
