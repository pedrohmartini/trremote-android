# Changelog

Versionamento [SemVer](https://semver.org/lang/pt-BR/) com `0.`: **MINOR** para funcionalidade
nova, **PATCH** para correção e ajuste de texto/layout. A versão fica em `app/build.gradle.kts`
(`versionName`, com `versionCode` sempre crescente).

## [0.2.1] - 2026-12-21

Visual novo, no estilo Material 3 Expressive.

- Visual novo da lista: cada torrent num cartão arredondado, com ícone colorido do estado, barra de
  progresso ondulada enquanto baixa e velocidades só quando há tráfego.
- Barra de cima maior, que encolhe ao rolar a lista; busca em formato de pílula; aviso do modo
  tartaruga ao lado das velocidades.
- Seleção: ações numa barra flutuante embaixo e contagem de selecionados na barra de cima.
- Detalhes do torrent: cabeçalho com anel de progresso, aba Geral em blocos (Transferência,
  Atividade, Informações) e cartões nas abas Arquivos, Peers e Trackers.
- Deslizar o cartão de um torrent para o lado inicia ou pausa.
- Botão "+ Adicionar", que encolhe para só o "+" ao rolar a lista.
- Ícones Material Symbols Rounded em toda a interface.
- Telas vazias e de erro com ícone grande, e aviso de conexão perdida em cartão arredondado.
- Servidores, edição de servidor, preferências, estatísticas, adicionar torrent e "Sobre" no mesmo
  estilo: cartões e blocos arredondados.

## [0.2.0] - 2026-12-08

- Modo tartaruga: botão na barra de cima liga e desliga os limites alternativos do servidor.
- Preferências do servidor (menu ⋮): limites de velocidade e horário do modo tartaruga, semeadura,
  pastas, rede (com teste de porta e lista de bloqueio) e filas.
- Estatísticas do servidor (menu ⋮): desta sessão e totais.
- Detalhes do torrent: aba Peers.

## [0.1.0] - 2026-12-08

Primeira versão.

- Material You, tema claro/escuro do sistema, somente retrato, ícone igual ao do desktop e tela
  "Sobre".
- Cliente RPC do Transmission (ainda sem interface): sessão, lista de torrents, ações e adição
  por link ou arquivo `.torrent`, com testes.
- Perfis de servidor: lista, cadastro e edição, escolha do servidor ativo e teste de conexão;
  senhas cifradas com o Android Keystore; HTTP sem TLS permitido.
- Lista de torrents como tela inicial: progresso, status, velocidades e tempo restante; filtros por
  status, busca, ordenação, troca de servidor e atualização a cada 3 s com a tela visível.
- Ações nos torrents: toque longo seleciona um ou vários; iniciar, iniciar agora, pausar, verificar
  dados, reanunciar e remover (com confirmação e opção de apagar os dados).
- Adicionar torrent: botão **+** na lista, link magnet/URL ou arquivo `.torrent`, escolha do
  servidor e da pasta, opção de iniciar pausado; abre links `magnet:`, arquivos `.torrent` e
  "Compartilhar" vindos de outros apps.
- Detalhes do torrent: abas Geral, Arquivos e Trackers (somente leitura), com as mesmas ações da
  lista.
