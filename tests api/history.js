{
  const form = $('historyForm');
  const picker = $('historyRow');
  const result = $('historyResult');
  let rows = [];
  let revision = 0;

  function clearResult() {
    revision++;
    result.hidden = true;
    result.textContent = '';
  }

  function displayActual(row) {
    $('actualAmount').textContent = money(row.amount);
    $('actualMemo').textContent = row.description ?? 'Chưa có nội dung';
  }

  $('loadHistory').addEventListener('click', async () => {
    clearResult();
    form.hidden = true;
    $('loadHistory').disabled = true;
    $('historyNotice').textContent = 'Đang đọc lịch sử…';
    const selected = picker.value;
    try {
      const response = await request('/api/history');
      rows = response.data;
      picker.replaceChildren();
      for (const row of rows) {
        const date = new Date(row.transactionDate).toLocaleString('vi-VN');
        const label = [date, money(row.amount), row.provider].filter(Boolean).join(' · ');
        picker.add(new Option(label, row.transactionNumber));
      }
      if (rows.some(row => row.transactionNumber === selected)) picker.value = selected;
      form.hidden = rows.length === 0;
      if (rows.length) displayActual(rows[picker.selectedIndex]);
      $('historyNotice').textContent = rows.length ? 'Đã đọc ' + rows.length + ' giao dịch tiền vào.' : 'Lịch sử hiện chưa có giao dịch tiền vào.';
    } catch (error) {
      $('historyNotice').textContent = error.message;
    } finally {
      $('loadHistory').disabled = false;
    }
  });

  form.addEventListener('input', clearResult);
  picker.addEventListener('change', () => {
    clearResult();
    displayActual(rows[picker.selectedIndex]);
  });
  $('memoRule').addEventListener('change', () => {
    clearResult();
    $('expectedLabel').textContent = $('memoRule').value === 'code' ? 'Mã đơn dự kiến' : 'Nội dung dự kiến';
  });
  form.addEventListener('submit', async event => {
    event.preventDefault();
    clearResult();
    const submitted = revision;
    const rule = $('memoRule').value;
    $('checkHistory').disabled = true;
    try {
      const response = await request('/api/history/check', {
        transactionNumber: picker.value,
        amount: Number($('expectedAmount').value),
        expected: $('expectedMemo').value,
        rule
      });
      if (submitted !== revision) return;
      rows[picker.selectedIndex] = response.transaction;
      displayActual(response.transaction);
      const check = response.comparison;
      result.dataset.kind = check.amountMatches && check.memoMatches ? 'matched' : 'review';
      result.textContent = comparisonText(check, rule === 'code' ? 'Mã đơn' : 'Nội dung');
    } catch (error) {
      if (submitted !== revision) return;
      result.dataset.kind = 'review';
      result.textContent = error.message;
    } finally {
      if (submitted === revision) result.hidden = false;
      $('checkHistory').disabled = false;
    }
  });
}
