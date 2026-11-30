#!/usr/bin/env bash
# Levanta el dashboard y prueba sus controles de seguridad con pedidos HTTP reales.
# Uso: bash scripts/http-security-check.sh   (necesita la carpeta out/ compilada)
set -uo pipefail
cd "$(dirname "$0")/.."

PORT=18080
BASE="http://127.0.0.1:$PORT"
export MC_PASS_OPERADOR="clave-operador-ci-1"
export MC_PASS_BACKOFFICE="clave-backoffice-ci-2"
export MC_PASS_SUPERVISORA="clave-supervisora-ci-3"
export MC_PASS_ADMIN="clave-admin-ci-4"
JAR_LOG=$(mktemp)
java -Dfile.encoding=UTF-8 -cp out minicalypso.Main --web "$PORT" >"$JAR_LOG" 2>&1 &
PID=$!
trap 'kill $PID 2>/dev/null' EXIT
for _ in $(seq 1 50); do curl -s -o /dev/null "$BASE/login" && break; sleep 0.2; done

ok=0; fail=0
check() { if [ "$1" = "$2" ]; then ok=$((ok+1)); echo "  OK    $3"; else fail=$((fail+1)); echo "  FALLA $3 (esperado $2, vino $1)"; fi; }
code() { curl -s -o /dev/null -w "%{http_code}" "$@"; }
JAR=$(mktemp)

check "$(code "$BASE/")" 303 "sin sesion, el dashboard redirige al login"
check "$(code -X POST -d 'x=1' "$BASE/reset")" 303 "sin sesion, la API no ejecuta nada"
check "$(code -H "Host: evil.example:$PORT" "$BASE/login")" 400 "un Host ajeno se rechaza"
check "$(code -d 'user=operador&password=mala-clave-123' "$BASE/login")" 401 "clave incorrecta: 401"

headers=$(curl -s -D - -o /dev/null -c "$JAR" -d "user=operador&password=$MC_PASS_OPERADOR" "$BASE/login")
check "$(echo "$headers" | grep -ci 'set-cookie: mc_session=.*HttpOnly; SameSite=Strict')" 1 "login correcto: cookie HttpOnly y SameSite=Strict"

page=$(curl -s -D "$JAR.h" -b "$JAR" "$BASE/")
check "$(grep -ci '^content-security-policy:' "$JAR.h")" 1 "el dashboard manda Content-Security-Policy"
check "$(grep -ci '^x-frame-options: DENY' "$JAR.h")" 1 "el dashboard no se puede embeber (X-Frame-Options)"
CSRF=$(echo "$page" | grep -o 'name="csrf" value="[^"]*"' | head -1 | sed 's/.*value="//; s/"$//')
check "$([ ${#CSRF} -ge 40 ] && echo si)" si "la pagina trae token CSRF"

check "$(code -b "$JAR" -d 'days=1' "$BASE/eod")" 403 "POST sin token CSRF: 403"
check "$(code -b "$JAR" -H 'Origin: https://evil.example' -d "csrf=$CSRF&days=1" "$BASE/eod")" 403 "POST desde otro sitio (Origin): 403"
check "$(code -b "$JAR" -d "csrf=$CSRF&$(head -c 20000 /dev/zero | tr '\0' 'a')=1" "$BASE/eod")" 413 "body de mas de 16 KB: 413"

curl -s -o /dev/null -b "$JAR" -d "csrf=$CSRF" "$BASE/reset"
check "$(curl -s -b "$JAR" "$BASE/" | grep -c 'no tiene permiso para esta accion')" 1 "el operador no puede reiniciar (rol)"

curl -s -o /dev/null -b "$JAR" -d "csrf=$CSRF&id=../../etc/passwd" "$BASE/scenario"
check "$(curl -s -b "$JAR" "$BASE/" | grep -c 'Dato invalido')" 1 "un dato invalido se rechaza"

curl -s -o /dev/null -b "$JAR" -d "csrf=$CSRF" "$BASE/logout"
check "$(code -b "$JAR" "$BASE/")" 303 "despues de cerrar sesion, la cookie ya no sirve"

for _ in 1 2 3 4 5; do code -d 'user=admin&password=otra-mala-clave' "$BASE/login" >/dev/null; done
check "$(code -d "user=admin&password=$MC_PASS_ADMIN" "$BASE/login")" 401 "tras 5 fallos, el usuario queda bloqueado"

echo
echo "$ok OK, $fail fallidos"
[ "$fail" -eq 0 ] || { echo "--- log del servidor ---"; tail -30 "$JAR_LOG"; exit 1; }
