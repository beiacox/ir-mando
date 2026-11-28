#!/bin/bash
# Descarga (solo lo necesario, con sparse-checkout) las bases de códigos IR en .descargas/
# y regenera android/app/src/main/assets/codigos.txt.
set -e
cd "$(dirname "$0")/.."
mkdir -p .descargas && cd .descargas
if [ ! -d irdb ]; then
  git clone --depth 1 --filter=blob:none --sparse https://github.com/Lucaslhm/Flipper-IRDB.git irdb
fi
( cd irdb && git pull -q --depth 1 || true
  { echo '/TVs/'; echo '/Universal_TV_Remotes/'; echo '/Monitors/'
    git ls-tree -r --name-only HEAD | grep '^_Converted_' | grep -iE '/(TV|LCD|LED|Television|TV_[^/]*|[^/]*_TV)/|Aiwa' | sed 's|^|/|'
  } | git sparse-checkout set --no-cone --stdin )
if [ ! -d probonopd ]; then
  git clone --depth 1 --filter=blob:none --sparse https://github.com/probonopd/irdb.git probonopd
fi
( cd probonopd && git pull -q --depth 1 || true
  { git ls-tree -r --name-only HEAD codes | awk -F/ 'NF==4' \
      | grep -iE '/(tv|television|plasma|unknown_tv|lcd|lcd tv|led tv|hdtv|tv/vcr|tv/dvd|tv combo)/' | sed 's|^|/|'
    echo '/codes/Aiwa/'; } | git sparse-checkout set --no-cone --stdin )
cd ..
python3 -I herramientas/construir_base.py
