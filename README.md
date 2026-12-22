# TrRemote para Android

Controle remoto para servidores [Transmission](https://transmissionbt.com/) pelo celular. É a versão
Android do [TrRemote](https://github.com/pedrohmartini/trremote), escrita do zero em Kotlin com
Jetpack Compose.

> **Projeto não oficial.** O TrRemote não tem ligação com o projeto Transmission.
> "Transmission" é usado aqui só para dizer com qual servidor ele conversa.

**Versão atual (0.2.1):** o app cadastra servidores, acompanha a lista de torrents (com filtros, busca
e ordenação), mostra os detalhes (geral, arquivos, peers e trackers), age sobre um ou vários deles
(iniciar, pausar, verificar, remover), liga o modo tartaruga, ajusta as preferências do servidor (inclusive limites de velocidade), mostra
estatísticas e peers, e adiciona torrents por link magnet, URL ou arquivo
`.torrent`, inclusive abertos por outros apps. O que vem a seguir está no [PLANO.md](PLANO.md).

Requer Android 8 ou mais novo.

## Compilar

É preciso o Android SDK (a forma mais simples é instalar o Android Studio) e a variável
`ANDROID_HOME` apontando para ele. O Gradle precisa do Java 17 a 25; o que vem com o Android Studio
serve (`org.gradle.java.home` em `~/.gradle/gradle.properties`).

```sh
./gradlew assembleDebug    # gera o APK de depuração
./gradlew installDebug     # instala no celular conectado
./gradlew test             # testes de unidade
./gradlew assembleRelease  # APK otimizado (R8), para uso no dia a dia
```

Para gerar o APK de uma vez (testa, compila e copia para `dist/`):

```sh
./gerar-apk.sh              # só gera o APK
./gerar-apk.sh --instalar   # gera e instala no celular conectado
```

O APK de *release* só sai assinado se existir `~/Chaves/trremote-android/keystore.properties`, com
`storeFile` (nome do `.jks` na mesma pasta), `keyAlias` e `password`. A versão de depuração usa um
ID próprio (`.debug`) e pode ficar instalada junto com a de release.

## Licença

[GPL-2.0-or-later](LICENSE).

Os ícones da interface (exceto a tartaruga e o ícone do app) são do
[Material Symbols](https://github.com/google/material-design-icons), do Google, sob a licença
[Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0).
