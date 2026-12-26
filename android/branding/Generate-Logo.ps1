$ErrorActionPreference = 'Stop'
& python (Join-Path $PSScriptRoot 'generate-logo.py')
exit $LASTEXITCODE
