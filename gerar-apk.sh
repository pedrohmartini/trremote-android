#!/usr/bin/env bash
# Gera o APK de release assinado em dist/.
#
#   ./gerar-apk.sh              testa e gera o APK
#   ./gerar-apk.sh --instalar   faz o mesmo e instala no celular conectado
set -euo pipefail
cd "$(dirname "$0")"

instalar=false
case "${1:-}" in
    "") ;;
    --instalar) instalar=true ;;
    *) echo "Uso: $0 [--instalar]" >&2; exit 2 ;;
esac

# Sem a chave, o Gradle gera um APK sem assinatura, que o Android recusa.
chave="$HOME/Chaves/trremote-android/keystore.properties"
if [[ ! -f $chave ]]; then
    echo "Chave de assinatura não encontrada: $chave" >&2
    echo "Restaure a pasta trremote-android do seu backup." >&2
    exit 1
fi

versao=$(sed -n 's/^ *versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
echo "Gerando o TrRemote $versao..."
./gradlew test assembleRelease

mkdir -p dist
apk="dist/trremote-android-$versao.apk"
install -m 644 app/build/outputs/apk/release/app-release.apk "$apk"
echo
echo "APK pronto: $PWD/$apk"

if $instalar; then
    # O adb não costuma estar no PATH; procura dentro do SDK.
    adb=$(command -v adb || echo "${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb")
    echo "Instalando no celular (deixe a tela desbloqueada)..."
    # -r atualiza por cima, mantendo os perfis salvos.
    "$adb" install -r "$apk"
fi
