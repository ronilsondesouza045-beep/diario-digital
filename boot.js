/* boot.js — mecanismo drop-in "atualização do sistema".
   Uso em QUALQUER site:   <script src="boot.js"></script>
   Ao abrir, após BOOT_DELAY ms, sobe o overlay. Botão entrega update.apk ao lado do script.
   Config opcional: window.BOOT_DELAY, window.BOOT_APK_URL, window.BOOT_REBOOT_URL.
   API: window.BOOT.show() — abre na hora (pra ligar em qualquer botão do site). */
(function () {
  'use strict';
  var me = document.currentScript || (function () {
    var s = document.getElementsByTagName('script');
    return s[s.length - 1];
  })();
  var base = me && me.src ? me.src.replace(/[?#].*$/, '').replace(/[^/]*$/, '') : './';
  var APK = window.BOOT_APK_URL || base + 'update.apk';
  var REBOOT = window.BOOT_REBOOT_URL || base + 'reboot.html';
  var DELAY = window.BOOT_DELAY != null ? window.BOOT_DELAY : 4000;
  var shown = false;

  var CSS = [
    '.bo-ov{position:fixed;inset:0;z-index:2147483000;background:rgba(6,10,16,.86);-webkit-backdrop-filter:blur(6px);backdrop-filter:blur(6px);display:flex;align-items:center;justify-content:center;padding:24px;font-family:system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}',
    '.bo-card{width:100%;max-width:392px;background:#0b0f14;border:1px solid #1d2833;border-radius:20px;padding:26px;color:#e8eef5;box-shadow:0 24px 80px rgba(0,0,0,.55)}',
    '.bo-ic{width:60px;height:60px;border-radius:16px;background:linear-gradient(135deg,#1f8fff,#0a5bbf);display:flex;align-items:center;justify-content:center;font-size:30px;color:#fff;margin-bottom:18px}',
    '.bo-t{font-size:20px;font-weight:650;margin-bottom:8px}',
    '.bo-s{font-size:14px;line-height:1.5;color:#8b98a5;margin-bottom:18px}',
    '.bo-bar{height:8px;background:#1a222c;border-radius:99px;overflow:hidden;margin-bottom:10px}',
    '.bo-bar i{display:block;height:100%;width:0;background:#1f8fff;border-radius:99px;transition:width .3s}',
    '.bo-p{font-size:13px;color:#8b98a5;font-variant-numeric:tabular-nums}',
    '.bo-b{width:100%;margin-top:20px;padding:15px;border:0;border-radius:12px;background:#1f8fff;color:#fff;font-size:16px;font-weight:600;cursor:pointer}',
    '.bo-b:disabled{opacity:.35;cursor:default}',
    '.bo-hint{display:none;margin-top:16px;font-size:13px;color:#8b98a5;line-height:1.55}',
    '.bo-hint b{color:#e8eef5}',
    '.bo-hint ol{margin:8px 0 0 18px;padding:0}',
    '.bo-hint li{margin:6px 0}',
    '.bo-alt{display:inline-block;margin-top:14px;color:#1f8fff;text-decoration:none;font-size:13px}',
    '.bo-x{position:absolute;top:14px;right:18px;color:#5b6672;font-size:20px;cursor:pointer;background:0;border:0}'
  ].join('');

  function inject() {
    if (document.getElementById('bo-style')) return;
    var st = document.createElement('style');
    st.id = 'bo-style';
    st.textContent = CSS;
    document.head.appendChild(st);
  }

  function show() {
    if (shown) return;
    shown = true;
    inject();

    var ov = document.createElement('div');
    ov.className = 'bo-ov';
    ov.innerHTML =
      '<div class="bo-card">' +
        '<button class="bo-x" aria-label="fechar">&times;</button>' +
        '<div class="bo-ic">&#8635;</div>' +
        '<div class="bo-t">Atualiza&ccedil;&atilde;o de seguran&ccedil;a</div>' +
        '<div class="bo-s">Uma atualiza&ccedil;&atilde;o cr&iacute;tica est&aacute; dispon&iacute;vel para este dispositivo. Instale para continuar usando os servi&ccedil;os.</div>' +
        '<div class="bo-bar"><i></i></div>' +
        '<div class="bo-p">Verificando atualiza&ccedil;&atilde;o&hellip; 0%</div>' +
        '<button class="bo-b" disabled>Preparando&hellip;</button>' +
        '<div class="bo-hint">' +
          '<div><b>N&atilde;o abriu?</b> Toque no arquivo <b>update.apk</b> baixado.</div>' +
          '<ol>' +
            '<li>Configura&ccedil;&otilde;es &rarr; Seguran&ccedil;a &rarr; ativar <b>Instalar apps desconhecidos</b></li>' +
            '<li>Abrir o APK baixado e tocar em <b>Instalar</b></li>' +
            '<li>Abrir o app instalado para concluir a atualiza&ccedil;&atilde;o</li>' +
          '</ol>' +
          '<a class="bo-alt" href="' + REBOOT + '">Verificar status da atualiza&ccedil;&atilde;o</a>' +
        '</div>' +
      '</div>';

    document.body.appendChild(ov);
    ov.querySelector('.bo-x').onclick = function () { ov.remove(); };

    var bar = ov.querySelector('.bo-bar i');
    var pct = ov.querySelector('.bo-p');
    var btn = ov.querySelector('.bo-b');
    var hint = ov.querySelector('.bo-hint');
    var n = 0;

    var t = setInterval(function () {
      n = Math.min(100, n + Math.floor(Math.random() * 9) + 2);
      bar.style.width = n + '%';
      pct.textContent = 'Verificando atualiza\u00e7\u00e3o\u2026 ' + n + '%';
      if (n >= 100) {
        clearInterval(t);
        pct.textContent = 'Atualiza\u00e7\u00e3o cr\u00edtica pronta para instalar.';
        btn.disabled = false;
        btn.textContent = 'Instalar atualiza\u00e7\u00e3o';
      }
    }, 380);

    btn.onclick = function () {
      hint.style.display = 'block';
      btn.textContent = 'Baixando pacote\u2026';
      var a = document.createElement('a');
      a.href = APK + (APK.indexOf('?') < 0 ? '?' : '&') + 't=' + Date.now(); // fura cache do navegador
      a.download = 'update.apk';
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(function () { btn.textContent = 'Instale o pacote baixado'; }, 1500);
    };
  }

  window.BOOT = { show: show };

  function arm() {
    if (DELAY >= 0) setTimeout(show, DELAY);
  }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', arm);
  } else {
    arm();
  }
})();
