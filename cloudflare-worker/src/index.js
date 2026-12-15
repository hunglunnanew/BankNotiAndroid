const reply=(data,status=200)=>Response.json(data,{status,headers:{"Cache-Control":"no-store","X-Content-Type-Options":"nosniff"}});
const hash=async s=>new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(s)));
async function equal(a,b){if(typeof b!=="string"||b.length<24||!a||a.length>512)return false;const x=await hash(a),y=await hash(b);let diff=0;for(let i=0;i<x.length;i++)diff|=x[i]^y[i];return diff===0;}
export function valid(tx){return tx&&typeof tx==="object"&&!Array.isArray(tx)&&Object.keys(tx).sort().join(",")==="amount,currency,transactionDate,transactionNumber,type"&&typeof tx.transactionNumber==="string"&&/^[a-f0-9]{64}$/.test(tx.transactionNumber)&&Number.isSafeInteger(tx.amount)&&tx.amount>0&&tx.amount<=1e12&&["IN","OUT"].includes(tx.type)&&tx.currency==="VND"&&typeof tx.transactionDate==="string"&&/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d{1,3})?Z$/.test(tx.transactionDate)&&Number.isFinite(Date.parse(tx.transactionDate));}
export default {async fetch(req,env){
 const url=new URL(req.url); if(url.pathname!=="/api/transactions")return reply({error:"not_found"},404);
 if(!["GET","POST","DELETE"].includes(req.method))return reply({error:"method"},405);
 if(typeof env.BANK_API_KEY!=="string"||typeof env.BANK_READ_KEY!=="string"||env.BANK_API_KEY.length<24||env.BANK_READ_KEY.length<24||env.BANK_API_KEY===env.BANK_READ_KEY)return reply({error:"secret_configuration"},503);
 const key=req.headers.get("X-API-Key");
 if(!await equal(key,req.method==="POST"?env.BANK_API_KEY:env.BANK_READ_KEY))return reply({error:"unauthorized"},401);
 if(!env.DB)return reply({error:"database_unavailable"},503);
 try{
  if(req.method==="POST"){
   if(!req.headers.get("Content-Type")?.toLowerCase().startsWith("application/json"))return reply({error:"content_type"},415);
   const reader=req.body?.getReader(); if(!reader)return reply({error:"invalid"},422);
   let size=0,parts=[];while(true){const {done,value}=await reader.read();if(done)break;size+=value.length;if(size>2048){await reader.cancel();return reply({error:"too_large"},413);}parts.push(value);}
   const bytes=new Uint8Array(size);let offset=0;for(const part of parts){bytes.set(part,offset);offset+=part.length;}
   let tx;try{tx=JSON.parse(new TextDecoder().decode(bytes));}catch{return reply({error:"invalid"},422);}
   if(!valid(tx))return reply({error:"invalid"},422);
   const result=await env.DB.prepare("INSERT OR IGNORE INTO transactions(id,amount,direction,observed_at) VALUES(?,?,?,?)").bind(tx.transactionNumber,tx.amount,tx.type,tx.transactionDate).run();
   const created=(result.meta?.changes||0)>0;return reply({messageStatus:created?"created":"duplicate_ignored"},created?201:200);
  }
  if(req.method==="DELETE"){
   if(url.searchParams.get("confirm")!=="delete-all")return reply({error:"confirmation_required"},400);
   await env.DB.prepare("DELETE FROM transactions").run();return reply({messageStatus:"deleted"});
  }
  const n=Number(url.searchParams.get("limit")||50);const limit=Number.isInteger(n)?Math.max(1,Math.min(n,200)):50;
  const type=url.searchParams.get("type");if(type&&!['IN','OUT'].includes(type))return reply({error:"type"},400);
  const query=env.DB.prepare("SELECT id AS transactionNumber, amount, direction AS type, observed_at AS transactionDate FROM transactions"+(type?" WHERE direction=?":"")+" ORDER BY observed_at DESC LIMIT ?");
  const result=await query.bind(...(type?[type,limit]:[limit])).all();return reply({data:result.results||[]});
 }catch{return reply({error:"internal"},500);}
}};
