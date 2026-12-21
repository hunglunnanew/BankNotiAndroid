import argparse, datetime as dt, io, json, os, re, secrets, threading, time
import unicodedata
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import requests
from urllib.parse import urlsplit, parse_qs
import qrcode
import qrcode.image.svg

ROOT = Path(__file__).resolve().parent
API = 'https://banknoti-lunna.testhungw.workers.dev/api/transactions?type=IN&limit=200'
UTC = dt.timezone.utc
ORDERS = {}
LOCK = threading.RLock()
MODE = 'demo'
KEY = ''
# Public recipient details supplied by the project owner. These are not API secrets.
RECEIVER = {'bankCode': 'TPB', 'bankName': 'TPBank', 'accountNumber': '99220102008', 'accountName': 'nguyen van hung'}
PORT = 8765

def now(): return dt.datetime.now(UTC)
def parse_date(s):
    try:
        d = dt.datetime.fromisoformat(s.replace('Z', '+00:00'))
        return d.astimezone(UTC) if d.tzinfo else None
    except (ValueError, AttributeError, TypeError): return None

def load_api_key_file():
    """Read BANK_READ_KEY from key.txt beside server.py; never print or serve it."""
    path = ROOT / 'key.txt'
    if not path.is_file():
        raise SystemExit(
            'Khong tim thay key.txt. Hay copy key.txt.example thanh key.txt '
            'va dan BANK_READ_KEY vao dong duy nhat.'
        )
    try:
        lines = [line.strip() for line in path.read_text(encoding='utf-8-sig').splitlines()
                 if line.strip() and not line.lstrip().startswith('#')]
    except (OSError, UnicodeError):
        raise SystemExit('Khong doc duoc key.txt. Hay kiem tra quyen truy cap tep.')
    if len(lines) != 1:
        raise SystemExit('key.txt phai chi co mot dong BANK_READ_KEY (khong tinh dong ghi chu).')
    value = lines[0]
    if value.startswith('BANK_READ_KEY='):
        value = value.split('=', 1)[1].strip().strip('\"\'')
    if not value or value == 'PASTE_BANK_READ_KEY_HERE' or len(value) < 24 or any(ch.isspace() for ch in value):
        raise SystemExit('Gia tri trong key.txt khong hop le. Hay dan BANK_READ_KEY that vao.')
    return value

class ApiReadError(Exception):
    """Safe, user-facing API diagnostics. Never includes credentials or transaction content."""


def read_rows():
    try:
        with requests.get(API, headers={'X-API-Key': KEY, 'Accept': 'application/json'},
                          timeout=(10, 15), allow_redirects=False, stream=True) as res:
            status = res.status_code
            if status != 200:
                messages = {
                    401: 'BANK_READ_KEY không hợp lệ.',
                    403: 'Yêu cầu bị từ chối. Kiểm tra quyền truy cập Worker.',
                    404: 'Không tìm thấy endpoint /api/transactions.',
                    429: 'API đang giới hạn yêu cầu.',
                    503: 'Worker hoặc D1 chưa sẵn sàng.',
                }
                raise ApiReadError(f'Cloudflare HTTP {status}: ' + messages.get(status, 'API không trả HTTP 200; không theo chuyển hướng.'))
            raw = bytearray()
            for chunk in res.iter_content(chunk_size=65536):
                raw.extend(chunk)
                if len(raw) > 2_000_000:
                    raise ApiReadError('API trả về quá nhiều dữ liệu.')
    except requests.Timeout:
        raise ApiReadError('Hết thời gian chờ Cloudflare.') from None
    except requests.RequestException:
        raise ApiReadError('Không kết nối được Cloudflare. Kiểm tra Internet, DNS hoặc HTTPS.') from None

    try:
        payload = json.loads(raw)
    except (json.JSONDecodeError, UnicodeDecodeError):
        raise ApiReadError('Worker không trả về JSON hợp lệ. Kiểm tra phiên bản đang deploy.') from None
    if not isinstance(payload, dict):
        raise ApiReadError('Cấu trúc phản hồi API không hợp lệ.')
    if payload.get('error') == 'unauthorized':
        raise ApiReadError('Cloudflare từ chối khóa đọc (401). key.txt phải chứa BANK_READ_KEY, không phải BANK_API_KEY.')
    data = payload.get('data')
    if not isinstance(data, list):
        code = payload.get('error')
        if code == 'secret_configuration':
            raise ApiReadError('Worker thiếu cấu hình BANK_API_KEY hoặc BANK_READ_KEY. Kiểm tra Cloudflare Secrets.')
        if code == 'database_unavailable':
            raise ApiReadError('Worker chưa kết nối được D1 Database.')
        raise ApiReadError('API không trả trường data dạng danh sách. Hãy kiểm tra Worker có phải bản V2.4 không.')
    return [r for r in data if isinstance(r, dict)]

ORDER_CODE = r'DH[A-HJ-NP-Z]{10}'
VCB_PROVIDERS = {'vcb_digibank', 'vietcombank', 'vcb_digibiz'}

def history_entry(row):
    return {key: row.get(key) for key in ('transactionNumber', 'transactionDate', 'amount', 'provider', 'description')}

def canonical_memo(text):
    return unicodedata.normalize('NFC', text.replace('\r\n', '\n').replace('\r', '\n'))

def compare_transaction(row, amount, expected, rule):
    memo = row.get('description')
    memo_matches = None
    if isinstance(memo, str) and memo.strip():
        if rule == 'full':
            memo_matches = canonical_memo(memo) == canonical_memo(expected)
        else:
            # VCB sometimes joins its routing prefix directly to the order code.
            left = '' if row.get('provider') in VCB_PROVIDERS else r'(?<![^\W_])'
            codes = re.findall(left + ORDER_CODE + r'(?![^\W_])', memo.upper())
            memo_matches = set(codes) == {expected.upper()}
    return {'amountMatches': row.get('amount') == amount, 'memoMatches': memo_matches}

def match(order, rows):
    candidates = {}
    for r in rows:
        tid = r.get('transactionNumber')
        date = parse_date(r.get('transactionDate'))
        if not isinstance(tid, str) or tid in order['baseline'] or not date: continue
        if r.get('type') != 'IN' or type(r.get('amount')) is not int: continue
        if not order['start'] <= date <= order['expires']: continue
        check = compare_transaction(r, order['amount'], order['code'], 'code')
        if check['amountMatches'] or check['memoMatches']:
            candidates[tid] = check
    if not candidates:
        return 'waiting', 0, None
    if len(candidates) > 1:
        return 'review', len(candidates), None
    check = next(iter(candidates.values()))
    status = 'matched' if check['amountMatches'] and check['memoMatches'] else 'review'
    return status, 1, check

def public(o):
    result = {'id':o['id'], 'code':o['code'], 'amount':o['amount'], 'mode':MODE, 'expires':o['expires'].isoformat(), 'status':o['status'], 'candidates':o.get('candidates',0), 'comparison':o.get('comparison')}
    if 'demoTransaction' in o:
        result['demoTransactionId'] = o['demoTransaction']['transactionNumber']
    return result

class Handler(BaseHTTPRequestHandler):
    def log_message(self,*args): pass  # Never log credentials, request body or transaction data.
    def send(self, status, body, mime='application/json; charset=utf-8'):
        if not isinstance(body, bytes): body = json.dumps(body, ensure_ascii=False).encode()
        try:
            self.send_response(status); self.send_header('Content-Type', mime)
            self.send_header('Content-Length', str(len(body))); self.send_header('Cache-Control','no-store')
            self.send_header('X-Content-Type-Options','nosniff'); self.send_header('Referrer-Policy','no-referrer')
            self.send_header('X-Frame-Options','DENY')
            self.send_header('Content-Security-Policy',"default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self' https://img.vietqr.io; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'")
            self.end_headers(); self.wfile.write(body)
        except (BrokenPipeError, ConnectionResetError, ConnectionAbortedError):
            # The local HTTP client disconnected before receiving the response.
            self.close_connection = True
    def allowed(self):
        return self.headers.get('Host') in (f'127.0.0.1:{PORT}',f'localhost:{PORT}')
    def body(self):
        n=int(self.headers.get('Content-Length','0'))
        if not 0<n<=4096 or not self.headers.get('Content-Type','').startswith('application/json'): raise ValueError()
        obj=json.loads(self.rfile.read(n));
        if not isinstance(obj,dict): raise ValueError()
        return obj
    def do_GET(self):
        if not self.allowed(): return self.send(403,{'error':'Host không hợp lệ'})
        path=urlsplit(self.path); p=path.path
        files={'/':('index.html','text/html; charset=utf-8'),'/style.css':('style.css','text/css; charset=utf-8'),'/app.js':('app.js','text/javascript; charset=utf-8'),'/history.js':('history.js','text/javascript; charset=utf-8')}
        if p in files:
            f,m=files[p]; return self.send(200,(ROOT/f).read_bytes(),m)
        if p=='/api/config': return self.send(200,{'mode':MODE,'receiver':RECEIVER})
        if p == '/api/history':
            if MODE != 'live':
                return self.send(409, {'error': 'Lịch sử Cloudflare chỉ có ở chế độ live.'})
            try:
                rows = read_rows()
            except ApiReadError as e:
                return self.send(502, {'error': str(e)})
            return self.send(200, {'data': [history_entry(r) for r in rows if r.get('type') == 'IN']})
        if p=='/api/diagnostics':
            if MODE != 'live': return self.send(200, {'status':'demo', 'message':'Đang chạy chế độ demo.'})
            try:
                rows = read_rows()
                return self.send(200, {'status':'ok', 'records':len(rows), 'message':'Kết nối API đọc thành công.'})
            except ApiReadError as e:
                return self.send(502, {'status':'error', 'error':str(e)})
        oid=parse_qs(path.query).get('id',[''])[0]
        with LOCK:
            o=ORDERS.get(oid)
            if not o: return self.send(404,{'error':'Không tìm thấy đơn'})
            if p=='/api/qr':
                image=qrcode.make('BANKNOTI-DEMO:'+o['code']+':'+str(o['amount']),image_factory=qrcode.image.svg.SvgPathImage,box_size=8,border=4)
                buf=io.BytesIO();image.save(buf); return self.send(200,buf.getvalue(),'image/svg+xml')
            if p!='/api/status': return self.send(404,{'error':'Không tìm thấy'})
            if o['status'] in ('demo_success','expired'): return self.send(200,public(o))
            if now()>o['expires']:
                if o['status']=='waiting': o['status']='expired'
                return self.send(200,public(o))
            if MODE=='live' and time.monotonic()-o['checked']>=4:
                o['checked']=time.monotonic()
                try:
                    o['status'],o['candidates'],o['comparison']=match(o,read_rows())
                except ApiReadError as e:
                    return self.send(502, {'error':str(e)})
                except Exception:
                    return self.send(502, {'error':'Lỗi nội bộ khi đọc API. Thử lại sau.'})
            return self.send(200,public(o))
    def do_POST(self):
        if not self.allowed() or self.headers.get('Origin') not in (f'http://127.0.0.1:{PORT}', f'http://localhost:{PORT}'):
            return self.send(403,{'error':'Chỉ chấp nhận yêu cầu từ trang local.'})
        try: data=self.body()
        except Exception: return self.send(400,{'error':'Dữ liệu không hợp lệ'})
        if self.path == '/api/history/check':
            if MODE != 'live':
                return self.send(409, {'error': 'Lịch sử Cloudflare chỉ có ở chế độ live.'})
            amount, expected = data.get('amount'), data.get('expected')
            rule, tid = data.get('rule'), data.get('transactionNumber')
            if type(amount) is not int or not 1 <= amount <= 10**12:
                return self.send(400, {'error': 'Số tiền phải là số nguyên từ 1 đến 1.000.000.000.000 VND.'})
            if not isinstance(expected, str) or not expected.strip() or len(expected) > 512:
                return self.send(400, {'error': 'Nhập nội dung dự kiến từ 1 đến 512 ký tự.'})
            if rule not in ('full', 'code') or (rule == 'code' and not re.fullmatch(ORDER_CODE, expected.upper())):
                return self.send(400, {'error': 'Mã đơn của trang gồm DH và 10 chữ cái, không dùng I hoặc O.'})
            if not isinstance(tid, str) or not re.fullmatch(r'[0-9a-f]{64}', tid):
                return self.send(400, {'error': 'Chọn một giao dịch trong lịch sử.'})
            try:
                row = next((r for r in read_rows() if r.get('transactionNumber') == tid and r.get('type') == 'IN'), None)
            except ApiReadError as e:
                return self.send(502, {'error': str(e)})
            if row is None:
                return self.send(404, {'error': 'Giao dịch đã rời danh sách. Hãy tải lại lịch sử.'})
            return self.send(200, {'transaction': history_entry(row), 'comparison': compare_transaction(row, amount, expected, rule)})
        with LOCK:
            if self.path=='/api/orders':
                amount=data.get('amount')
                if type(amount) is not int or not 1000<=amount<=100_000_000: return self.send(400,{'error':'Số tiền từ 1.000 đến 100.000.000 VND.'})
                for k,o in list(ORDERS.items()):
                    if now()>o['expires']+dt.timedelta(minutes=15): ORDERS.pop(k,None)
                if len(ORDERS)>=30: return self.send(429,{'error':'Quá nhiều đơn thử nghiệm. Khởi động lại server.'})
                baseline=set()
                if MODE=='live':
                    try:
                        baseline={r['transactionNumber'] for r in read_rows() if isinstance(r.get('transactionNumber'),str)}
                    except ApiReadError as e:
                        return self.send(502, {'error':str(e)})
                    except Exception:
                        return self.send(502, {'error':'Lỗi nội bộ khi tạo mốc kiểm tra API. Không có dữ liệu đơn hàng nào được tạo.'})
                start=now(); oid=secrets.token_urlsafe(24);code='DH'+''.join(secrets.choice('ABCDEFGHJKLMNPQRSTUVWXYZ') for _ in range(10))
                o={'id':oid,'code':code,'amount':amount,'baseline':baseline,'start':start,'expires':start+dt.timedelta(minutes=10),'status':'waiting','checked':0}
                ORDERS[oid]=o; return self.send(201,public(o))
            if self.path=='/api/demo-paid' and MODE=='demo':
                o=ORDERS.get(data.get('id',''))
                if not o: return self.send(404,{'error':'Không tìm thấy đơn giả lập.'})
                if o['status'] == 'demo_success':
                    return self.send(200, public(o))
                observed = now()
                if observed > o['expires']: return self.send(404,{'error':'Đơn đã hết hạn.'})
                row = {
                    'transactionNumber': 'DEMO-' + secrets.token_hex(6).upper(),
                    'transactionDate': observed.isoformat(), 'type': 'IN',
                    'amount': o['amount'], 'description': o['code']
                }
                status, o['candidates'], o['comparison'] = match(o, [row])
                o['demoTransaction'] = row
                o['status'] = 'demo_success' if status == 'matched' else status
                return self.send(200, public(o))
        return self.send(404,{'error':'Không tìm thấy'})

if __name__=='__main__':
    # LUNNA_GATEWAY_DISPATCH_V1
    import sys as _lunna_sys
    if _lunna_sys.argv[1:2] == ['--v3']:
        del _lunna_sys.argv[1]
        from gateway_server import main as _lunna_main
        _lunna_main()
        raise SystemExit(0)
    parser=argparse.ArgumentParser();parser.add_argument('--live',action='store_true');parser.add_argument('--port',type=int,default=8765);args=parser.parse_args();PORT=args.port
    if args.live:
        MODE='live';KEY=load_api_key_file()
        try:
            initial_rows = read_rows()
        except ApiReadError as e:
            raise SystemExit(f'Khong the ket noi API: {e}') from None
        print(f'API read OK. So ban ghi doc duoc: {len(initial_rows)}. Khong hien thi noi dung giao dich.', flush=True)
    print(f'BankNoti Checkout [{MODE}] http://127.0.0.1:{PORT}',flush=True)
    ThreadingHTTPServer(('127.0.0.1',PORT),Handler).serve_forever()
