const $=id=>document.getElementById(id);let mode='demo',order=null,busy=false,generation=0,receiver=null;
const money=n=>new Intl.NumberFormat('vi-VN',{style:'currency',currency:'VND'}).format(n);
async function request(path,data){const r=await fetch(path,data===undefined?{}:{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)});const j=await r.json();if(!r.ok)throw Error(j.error||'Lỗi kết nối');return j;}
function comparisonText(check, label) {
  const amount = check.amountMatches ? 'Số tiền khớp' : 'Số tiền sai';
  if (check.memoMatches === null) return amount + ' · Lịch sử thiếu nội dung';
  return amount + ' · ' + label + (check.memoMatches ? ' khớp' : ' sai');
}

function playDemoEffect() {
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const icon = $('resultIcon');
  for (const animation of icon.getAnimations()) animation.cancel();
  icon.animate([
    { transform: 'scale(0.65)', opacity: 0 },
    { transform: 'scale(1.1)', opacity: 1, boxShadow: '0 0 0 8px #d8f6e3', offset: 0.6 },
    { transform: 'scale(1)', opacity: 1, boxShadow: '0 0 0 16px transparent' }
  ], { duration: 850, easing: 'ease-out' });
}

function render(o) {
  order = o;
  const matched = o.mode === 'live' && o.status === 'matched' &&
    o.candidates === 1 && o.comparison?.amountMatches === true && o.comparison?.memoMatches === true;
  const demoSuccess = o.mode === 'demo' && o.status === 'demo_success';
  const showResult = matched || demoSuccess;
  const wasHidden = $('paymentResult').hidden;
  $('checkout').hidden = showResult;
  $('paymentResult').hidden = !showResult;
  if (showResult) {
    $('resultTitle').textContent = demoSuccess ? 'Thanh toán thành công (GIẢ LẬP)' : 'Đã khớp giao dịch';
    $('resultAmount').textContent = money(o.amount);
    $('resultCode').textContent = o.code;
    $('demoReference').hidden = !demoSuccess || !o.demoTransactionId;
    $('demoTransactionId').textContent = o.demoTransactionId || '';
    $('replayEffect').hidden = !demoSuccess;
    $('resultMessage').textContent = demoSuccess
      ? (o.comparison ? comparisonText(o.comparison, 'Mã đơn') : 'Giao dịch thử nghiệm')
      : 'Số tiền và mã đơn khớp nhật ký Cloudflare. Chưa có xác nhận độc lập từ ngân hàng.';
    if (wasHidden) {
      $('resultTitle').focus();
      if (demoSuccess) playDemoEffect();
    }
  }
  $('amountDisplay').textContent = money(o.amount);
  $('code').textContent = o.code;
  $('copy').disabled = false;
  const labels = {
    waiting: 'Chờ giao dịch',
    matched: 'Khớp nhật ký giao dịch',
    review: 'Cần đối chiếu',
    expired: 'Đã hết hạn',
    demo_success: 'Thành công (GIẢ LẬP)'
  };
  $('status').textContent = labels[o.status];
  $('status').dataset.kind = o.status;
  $('simulate').hidden = mode !== 'demo' || o.status !== 'waiting';
  $('detail').textContent = o.comparison ? comparisonText(o.comparison, 'Mã đơn') :
    o.candidates > 1 ? o.candidates + ' giao dịch có cùng số tiền hoặc mã đơn.' : '';
  tick();
}
function tick(){if(!order||!$('paymentResult').hidden)return;const n=Math.max(0,Math.ceil((Date.parse(order.expires)-Date.now())/1000));$('clock').textContent=`${String(Math.floor(n/60)).padStart(2,'0')}:${String(n%60).padStart(2,'0')}`;}
async function poll(){if(!order||busy||['expired','demo_success'].includes(order.status))return;busy=true;const g=generation;try{const o=await request('/api/status?id='+encodeURIComponent(order.id));if(g===generation){render(o);$('error').textContent='';}}catch(e){if(g===generation)$('error').textContent=e.message;}finally{busy=false;}}
function qrSource(o) {
  if (mode === 'demo') return '/api/qr?id=' + encodeURIComponent(o.id);
  const url = new URL(`https://img.vietqr.io/image/${receiver.bankCode}-${receiver.accountNumber}-qr_only.svg`);
  url.searchParams.set('amount', o.amount);
  url.searchParams.set('addInfo', o.code);
  url.searchParams.set('accountName', receiver.accountName);
  return url.href;
}

$('create').onclick = async () => {
  const amount = Number($('amount').value);
  if (!Number.isInteger(amount) || amount < 1000 || amount > 100000000) {
    $('error').textContent = 'Số tiền phải từ 1.000 đến 100.000.000 VND.';
    return;
  }
  $('create').disabled = true;
  $('error').textContent = '';
  try {
    const o = await request('/api/orders', {amount});
    generation++;
    render(o);
    $('qr').hidden = true;
    $('qrMessage').textContent = 'Đang tải mã QR…';
    $('qrMessage').hidden = false;
    $('qr').src = qrSource(o);
    $('setup').open = false;
    $('setupTitle').textContent = 'Tạo mã mới';
    $('amountDisplay').focus();
  } catch (error) {
    $('error').textContent = error.message;
  } finally {
    $('create').disabled = false;
  }
};
$('qr').onload = () => {
  $('qrMessage').hidden = true;
  $('qr').hidden = false;
};
$('qr').onerror = () => {
  $('qr').hidden = true;
  $('qrMessage').hidden = false;
  $('qrMessage').textContent = 'Không tải được mã QR.';
};
$('copy').onclick=async()=>{try{await navigator.clipboard.writeText(order.code);$('copy').textContent='Đã chép';setTimeout(()=>$('copy').textContent='Sao chép',1200);}catch{$('error').textContent='Không thể sao chép tự động.';}};
$('copyAccount').onclick=async()=>{try{await navigator.clipboard.writeText(receiver.accountNumber);$('copyAccount').textContent='Đã chép';setTimeout(()=>$('copyAccount').textContent='Sao chép',1200);}catch{$('error').textContent='Không thể sao chép số tài khoản.';}};
$('simulate').onclick = async () => {
  const current = generation;
  $('simulate').disabled = true;
  try {
    const updated = await request('/api/demo-paid', {id: order.id});
    if (current === generation) {
      generation++;
      render(updated);
    }
  } catch (error) {
    if (current === generation) $('error').textContent = error.message;
  } finally {
    $('simulate').disabled = false;
  }
};
$('replayEffect').onclick = playDemoEffect;
$('newOrder').onclick=()=>{generation++;order=null;$('checkout').hidden=true;$('paymentResult').hidden=true;$('setup').open=true;$('setupTitle').textContent='Thông tin chuyển khoản';$('amount').focus();};
(async () => {
  try {
    const config = await request('/api/config');
    mode = config.mode;
    receiver = config.receiver;
    for (const field of ['bankName', 'accountNumber', 'accountName']) $(field).textContent = receiver[field];
    $('mode').textContent = mode === 'live' ? 'Trực tiếp' : 'Giả lập';
    $('historyPanel').hidden = mode !== 'live';
    $('create').disabled = false;
    if (mode === 'live') {
      try {
        await request('/api/diagnostics');
      } catch (error) {
        $('error').textContent = error.message;
      }
    }
    setInterval(poll, 4000);
    setInterval(tick, 1000);
  } catch (error) {
    $('error').textContent = 'Không kết nối được máy chủ API test.';
  }
})();
