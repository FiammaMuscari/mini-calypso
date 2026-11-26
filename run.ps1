# Uso: ./run.ps1            demo por consola
#      ./run.ps1 --web      dashboard en http://localhost:8080
#      ./run.ps1 --test     tests
#      ./run.ps1 --snapshot snapshot/index.html
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
if (Test-Path out) { Remove-Item -Recurse -Force out }
$sources = Get-ChildItem -Recurse -Filter *.java src | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d out $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
java "-Dfile.encoding=UTF-8" -cp out minicalypso.Main @args
exit $LASTEXITCODE
