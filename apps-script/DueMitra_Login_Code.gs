/**
 * DueMitra — Gmail OTP login server (Google Apps Script)
 * ------------------------------------------------------
 * Paste this whole file into a NEW Google Sheet → Extensions → Apps Script.
 * Then Deploy → New deployment → Web app → Execute as: Me, Who has access: Anyone.
 * Copy the Web App URL and send it to Claude (it goes into Config.kt → AUTH_URL).
 *
 * What it stores (sheet "Users"): only the shop owner's Gmail, name, login dates.
 * Customer data, bills and khata NEVER come here — they stay on the phone.
 *
 * To block someone: change their "Status" cell to  Blocked
 */

const SHEET_NAME = 'Users';
const APP_NAME = 'DueMitra';
const BRAND = 'Tasrif Seva Point';

function doGet(e) {
  const p = (e && e.parameter) || {};
  let r;
  try {
    if (p.action === 'send') r = sendCode_(p);
    else if (p.action === 'verify') r = verify_(p);
    else r = { ok: true, msg: 'DueMitra login server is running' };
  } catch (err) {
    r = { ok: false, msg: 'server_error' };
  }
  return ContentService.createTextOutput(JSON.stringify(r)).setMimeType(ContentService.MimeType.JSON);
}

function cleanEmail_(s) { return String(s || '').trim().toLowerCase(); }

function sheet_() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  let sh = ss.getSheetByName(SHEET_NAME);
  if (!sh) {
    sh = ss.insertSheet(SHEET_NAME);
    sh.appendRow(['Email', 'Name', 'First login', 'Last login', 'Logins', 'Token', 'Status']);
    sh.setFrozenRows(1);
  }
  return sh;
}

function findRow_(email) {
  const sh = sheet_();
  const data = sh.getDataRange().getValues();
  for (let i = 1; i < data.length; i++) {
    if (String(data[i][0]).toLowerCase() === email) return { sh: sh, row: i + 1, values: data[i] };
  }
  return { sh: sh, row: 0, values: null };
}

function isBlocked_(email) {
  const f = findRow_(email);
  return f.values && String(f.values[6]).toLowerCase() === 'blocked';
}

function sendCode_(p) {
  const email = cleanEmail_(p.email);
  const name = String(p.name || '').trim().slice(0, 60);
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return { ok: false, msg: 'bad_email' };
  if (name.length < 2) return { ok: false, msg: 'bad_name' };
  if (isBlocked_(email)) return { ok: false, msg: 'blocked' };

  const cache = CacheService.getScriptCache();
  const cnt = Number(cache.get('cnt_' + email) || 0);
  if (cnt >= 5) return { ok: false, msg: 'too_many' };          // max 5 codes per hour per Gmail
  if (MailApp.getRemainingDailyQuota() < 1) return { ok: false, msg: 'quota' };
  cache.put('cnt_' + email, String(cnt + 1), 3600);

  const code = String(Math.floor(100000 + Math.random() * 900000));
  cache.put('otp_' + email, JSON.stringify({ code: code, name: name, tries: 0 }), 600); // valid 10 minutes

  const html =
    '<div style="font-family:Arial,sans-serif;max-width:420px;margin:auto;border:1px solid #e2e8f0;border-radius:16px;overflow:hidden">' +
    '<div style="background:#0B3D6B;color:#fff;padding:18px 20px;font-size:20px;font-weight:bold">' + APP_NAME + '</div>' +
    '<div style="padding:20px;color:#0f172a">' +
    '<p>নমস্কার ' + name + ',</p>' +
    '<p>আপনার DueMitra লগইন কোড:</p>' +
    '<p style="font-size:34px;letter-spacing:8px;font-weight:bold;color:#0D9488;margin:10px 0">' + code + '</p>' +
    '<p style="color:#64748b;font-size:13px">কোডটা ১০ মিনিট চালু থাকবে। কাউকে এই কোড দেবেন না।<br>' +
    'আপনি নিজে লগইন না করলে এই ইমেলটা উপেক্ষা করুন।</p>' +
    '<p style="color:#94a3b8;font-size:12px">Your DueMitra login code is ' + code + ' (valid 10 minutes).</p>' +
    '</div><div style="background:#f1f5f9;color:#64748b;font-size:12px;padding:12px 20px">by ' + BRAND + '</div></div>';

  MailApp.sendEmail({
    to: email,
    subject: APP_NAME + ' login code: ' + code,
    htmlBody: html,
    name: APP_NAME
  });
  return { ok: true, msg: 'sent' };
}

function verify_(p) {
  const email = cleanEmail_(p.email);
  const code = String(p.code || '').trim();
  const cache = CacheService.getScriptCache();
  const raw = cache.get('otp_' + email);
  if (!raw) return { ok: false, msg: 'expired' };
  const o = JSON.parse(raw);
  if (o.tries >= 5) { cache.remove('otp_' + email); return { ok: false, msg: 'too_many' }; }
  if (code !== o.code) {
    o.tries++;
    cache.put('otp_' + email, JSON.stringify(o), 600);
    return { ok: false, msg: 'wrong' };
  }
  cache.remove('otp_' + email);
  if (isBlocked_(email)) return { ok: false, msg: 'blocked' };
  const token = Utilities.getUuid();
  saveUser_(email, o.name, token);
  return { ok: true, msg: 'ok', token: token, name: o.name };
}

function saveUser_(email, name, token) {
  const f = findRow_(email);
  const now = new Date();
  if (f.row) {
    f.sh.getRange(f.row, 2).setValue(name);
    f.sh.getRange(f.row, 4).setValue(now);
    f.sh.getRange(f.row, 5).setValue(Number(f.values[4] || 0) + 1);
    f.sh.getRange(f.row, 6).setValue(token);
  } else {
    f.sh.appendRow([email, name, now, now, 1, token, 'Active']);
  }
}

/** Run this once from the editor (▶ Run) to give permission for sending email. */
function testSetup() {
  sheet_();
  Logger.log('Emails left today: ' + MailApp.getRemainingDailyQuota());
}
