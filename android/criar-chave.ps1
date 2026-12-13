# Cria a chave de publicacao (upload key) da Play Store. Rode UMA vez; a senha e sua.
# Gera android\fitcrat-upload.jks e android\keystore.properties (nenhum dos dois vai para o git).
$ErrorActionPreference = 'Stop'
$dir = $PSScriptRoot
$jks = Join-Path $dir 'fitcrat-upload.jks'
if (Test-Path $jks) { Write-Host "A chave ja existe: $jks (nada foi alterado)."; exit 0 }

$keytool = 'keytool'
if ($env:JAVA_HOME) { $keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
if (-not (Get-Command $keytool -ErrorAction SilentlyContinue)) {
    $studio = 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'
    if (Test-Path $studio) { $keytool = $studio } else { throw 'keytool nao encontrado. Defina JAVA_HOME.' }
}

function Read-Secret($label) {
    $s = Read-Host $label -AsSecureString
    [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))
}
$p1 = Read-Secret 'Crie uma senha para a chave (minimo 6 caracteres)'
$p2 = Read-Secret 'Repita a senha'
if ($p1 -ne $p2) { throw 'As senhas nao conferem.' }
if ($p1.Length -lt 6) { throw 'Senha curta demais.' }

$env:FITCRAT_KS_PASS = $p1
try {
    & $keytool -genkeypair -keystore $jks -alias fitcrat -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass:env FITCRAT_KS_PASS -keypass:env FITCRAT_KS_PASS -dname 'CN=FitCrat, O=FitCrat, C=BR'
    if ($LASTEXITCODE -ne 0) { throw 'Falha ao criar a chave.' }
} finally { Remove-Item Env:\FITCRAT_KS_PASS }

# formato .properties: barra invertida precisa ser duplicada
$esc = $p1.Replace('\', '\\')
$props = "storeFile=fitcrat-upload.jks`nkeyAlias=fitcrat`nstorePassword=$esc`nkeyPassword=$esc`n"
[IO.File]::WriteAllText((Join-Path $dir 'keystore.properties'), $props, (New-Object Text.UTF8Encoding $false))
Write-Host ''
Write-Host "Pronto: $jks"
Write-Host 'GUARDE uma copia do arquivo .jks e da senha em local seguro (sem eles, atualizar o app fica bem mais dificil).'
