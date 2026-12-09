# Plano — TrRemote para Android

Cada fase termina com algo que roda no celular (ou testes passando) e uma pausa para o usuário
testar antes de seguir.

## Fase 0 — Ambiente

- [x] Instalar o Android Studio (tarball oficial em `~/.local/share/android-studio` ou via
      JetBrains Toolbox; evitar o Flatpak, que atrapalha o acesso ao `adb`/USB).
- [x] Pelo Studio, instalar SDK Platform mais recente, Build-Tools e Platform-Tools (`adb`).
- [x] Definir `ANDROID_HOME` (`~/Android/Sdk`) e pôr `platform-tools` no `PATH`.
- [x] No Poco X7 Pro: Configurações → Sobre o telefone → tocar 7× em "Versão do HyperOS"
      para liberar as Opções do desenvolvedor; ativar **Depuração USB** e **Instalar via USB**
      (no HyperOS este último pode exigir conta Xiaomi logada). Alternativa: **Depuração sem fio**
      (`adb pair` + `adb connect`).
- [x] `adb devices` mostra o celular.

## Fase 1 — Esqueleto

- [x] Projeto Gradle (Kotlin DSL + version catalog `gradle/libs.versions.toml`), módulo `app`,
      pacote `io.github.pedrohmartini.trremote`.
- [x] Tela "Olá" em Compose com Material You e claro/escuro do sistema; travado em retrato.
- [x] Ícone provisório, nome "TrRemote".
- [x] `git init`, `.gitignore` (inclui `local.properties`, `*.jks`, `build/`), `LICENSE` (GPL-2.0),
      `README.md`, `CHANGELOG.md`.
- **Pronto quando:** `./gradlew installDebug` abre o app no Poco e as cores seguem o papel de parede.

## Fase 2 — Cliente RPC (sem interface)

- [x] `rpc/RpcClient`: POST JSON `{method, arguments, tag}`, repetição automática no 409 guardando
      o `X-Transmission-Session-Id`, Basic Auth, timeout configurável, erros tipados
      (rede, autenticação 401, resposta do servidor `result != "success"`).
- [x] Tipos: `Torrent`, `TorrentStatus` (0–6), `Session` (inclui `rpc-version`, `download-dir`),
      `TorrentFile`, `Tracker`.
- [x] Métodos: `session-get`, `torrent-get` (só os campos necessários), `torrent-start`,
      `torrent-start-now`, `torrent-stop`, `torrent-verify`, `torrent-reannounce`,
      `torrent-remove` (com/sem apagar dados), `torrent-add` (magnet/URL ou `metainfo` em base64).
- [x] Testes com MockWebServer (token 409, 401, parsing de torrent real). Referência:
      `../TrRemote/src/rpc/client.rs` e `types.rs`.
- **Pronto quando:** `./gradlew test` passa.

## Fase 3 — Perfis de servidor

- [x] Modelo de perfil igual ao desktop: nome, host, porta (9091), caminho
      (`/transmission/rpc`), HTTPS, usuário, senha, timeout (30 s).
- [x] DataStore para os perfis; senha cifrada com Keystore.
- [x] Telas: lista de perfis, criar/editar, botão **Testar conexão** (faz `session-get` e mostra a
      versão do Transmission), escolher o perfil ativo.
- [x] Permissão `INTERNET` no manifesto e HTTP liberado no `network_security_config`.
- [x] Permissão de rede local: com `targetSdk 37`, o Android 17+ exige `ACCESS_LOCAL_NETWORK`
      (pedida em tempo de execução) para acessar servidores da rede de casa.
- Perfis esperados: Raspberry, PC (casa), PC via VPN.
- **Pronto quando:** o teste de conexão funciona com os dois servidores de casa e com o PC pela VPN.
  - Testado: PC (casa), PC pela VPN e Raspberry pela VPN.

## Fase 4 — Lista de torrents

- [x] Barra superior: nome do perfil ativo (toque abre a troca de servidor) e velocidades
      totais ↓ ↑.
- [x] Item da lista: nome, barra de progresso, status, ↓/↑, tempo restante, tamanho.
- [x] Filtros por status com os mesmos nomes do desktop (`../TrRemote/src/filters.rs`): Todos,
      Baixando, Fila de download, Semeando, Fila de upload, Pausados, Completos, Incompletos,
      Ativos, Verificando, Com erro — com contagem; busca por nome; ordenação básica.
- [x] Atualização a cada 3 s (padrão do desktop) só com a tela visível
      (`repeatOnLifecycle`); puxar para atualizar; estados de "carregando", "sem conexão" e
      "lista vazia".
- **Pronto quando:** a lista acompanha o servidor em tempo real e os filtros batem com o desktop.

## Fase 5 — Ações

- [x] Toque longo entra em seleção múltipla; ações: iniciar, iniciar agora, pausar, verificar,
      reanunciar, remover.
- [x] Remover pede confirmação, com opção "apagar também os dados".
- [x] Retorno visual (snackbar) em erro. As ações na tela de detalhes ficam para a fase 7,
      quando a tela existir.
- **Pronto quando:** todas as ações funcionam em um e em vários torrents.

## Fase 6 — Adicionar torrent

- [x] Botão flutuante: colar link magnet/URL ou escolher arquivo `.torrent` (seletor do sistema).
- [x] Opções: pasta de download (padrão do servidor), iniciar pausado.
- [x] Abrir pelo sistema: links `magnet:` do navegador, arquivos `.torrent` (gerenciador de
      arquivos/downloads) e "Compartilhar" para o app — escolhendo o servidor se necessário.
- **Pronto quando:** tocar num magnet no navegador do Poco adiciona o torrent no servidor escolhido.

## Fase 7 — Detalhes do torrent

- [x] Abas **Geral** (status, progresso, tamanhos, razão, pasta, hash, datas, erro),
      **Arquivos** (lista com progresso, somente leitura) e **Trackers** (somente leitura).
- [x] Mesmas ações da lista (fase 5) na tela de detalhes.
- **Pronto quando:** as informações batem com as do desktop para o mesmo torrent.

## Fase 8 — Versão 0.1.0

- [x] Ícone definitivo; tela "Sobre" (versão, licença, link do repositório).
- [x] Chave de assinatura de release (`.jks` fora do git, com **backup** — sem ela, atualizar
      exige desinstalar); `./gradlew assembleRelease` com R8.
      Chave em `~/Chaves/trremote-android/`. **Pendente:** backup.
- [x] `versionName` SemVer `0.MINOR.PATCH` e `versionCode` crescente; entrada no `CHANGELOG.md`;
      propor a versão e pedir confirmação antes de criar a tag.
- [ ] Instalar o APK de release no Poco e usar por alguns dias.
      Instalado e funcionando em 2026-12-08; falta o período de uso.

## Depois (uma função por vez)

- [x] Modo tartaruga (ligar e desligar).
- [x] Limites de velocidade e demais preferências do servidor.
- [x] Estatísticas.
- [x] Peers (aba nos detalhes, somente leitura).

prioridade e seleção de arquivos (também ao adicionar,
lendo o `.torrent`) · mover dados de pasta · renomear · fila (mover para cima/baixo) ·
editar trackers · filtros por tracker e por pasta ·
gráfico de velocidade · troca automática de perfil (Wi-Fi de casa × VPN) · inglês · tablet/paisagem ·
publicar no GitHub (releases com APK).
