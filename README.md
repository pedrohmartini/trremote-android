# TrRemote para Android

Controle remoto para servidores [Transmission](https://transmissionbt.com/) pelo celular. É a versão
Android do [TrRemote](https://github.com/pedrohmartini/trremote), escrita do zero em Kotlin com
Jetpack Compose.

> **Projeto não oficial.** O TrRemote não tem ligação com o projeto Transmission.
> "Transmission" é usado aqui só para dizer com qual servidor ele conversa.

**Em desenvolvimento:** o app cadastra servidores, acompanha a lista de torrents (com filtros, busca
e ordenação), mostra os detalhes (geral, arquivos e trackers), age sobre um ou vários deles
(iniciar, pausar, verificar, remover) e adiciona torrents por link magnet, URL ou arquivo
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
```

## Licença

[GPL-2.0-or-later](LICENSE).
