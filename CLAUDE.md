# TrRemote para Android

Controle remoto para servidores Transmission, versão Android do TrRemote desktop
(`../TrRemote`, Rust + GTK 4). App **novo, 100% Kotlin**: não compartilha código com o desktop,
mas usa o desktop como referência de comportamento (RPC, filtros, nomes de status).
ID `io.github.pedrohmartini.trremote`. Licença GPL-2.0-or-later. Uso pessoal; repositório público no
GitHub (`pedrohmartini/trremote-android`): não versionar senhas, endereços reais nem chaves.
Sem Play Store.

O plano de trabalho está em [PLANO.md](PLANO.md). Siga as fases na ordem e marque o que for concluído.

## Como trabalhar

- Interface, mensagens e documentação em **português do Brasil**; código e identificadores em inglês;
  comentários em português.
- O usuário **nunca fez app Android**: explique conceitos novos do Android/Gradle de forma breve
  quando aparecerem pela primeira vez.
- Primeira versão = **só o básico** (ver PLANO.md). Funções extras entram depois, uma de cada vez.
- Faça commit e push somente quando o usuário pedir.

## Decisões fixas

- Kotlin + Jetpack Compose + Material 3, **Material You** (cores dinâmicas) com paleta própria de
  reserva; tema claro/escuro segue o sistema.
- Somente **retrato** (celular em pé) e somente **português** por enquanto.
- `minSdk 26` (Android 8). `targetSdk`/`compileSdk` = o mais recente estável.
- Rede: OkHttp + kotlinx.serialization, **protocolo RPC legado** do Transmission (RPC 2.x–4.x),
  igual ao desktop. Token anti-CSRF via HTTP 409 + `X-Transmission-Session-Id`; Basic Auth.
  `trackerList` só com `rpc-version >= 17`.
- **HTTP sem TLS é permitido** (rede local e acesso de fora via OpenVPN): liberar cleartext no
  `network_security_config`. HTTPS continua opcional por perfil.
- Senhas cifradas com chave do **Android Keystore** (AES-GCM) e guardadas no DataStore.
  Não usar `EncryptedSharedPreferences` (descontinuado).
- Troca de perfil/servidor **manual**. Sem notificações e sem trabalho em segundo plano:
  a atualização periódica só roda com a tela visível.
- Arquitetura simples: um módulo `app`, ViewModel + StateFlow, injeção de dependência manual
  (sem Hilt).

## Ambiente

- Celular de teste: **Poco X7 Pro** (HyperOS, arm64), via USB ou depuração sem fio.
- Compilar e instalar pelo terminal (`./gradlew`), para o Claude conseguir rodar; Android Studio
  serve para o SDK, emulador e pré-visualização.

## Comandos

```sh
./gradlew assembleDebug        # gera o APK de depuração
./gradlew installDebug         # instala no celular conectado (adb)
./gradlew test                 # testes de unidade
adb logcat -s TrRemote         # logs do app
```
