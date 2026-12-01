param(
    [Parameter(Mandatory, Position = 0)]
    [ValidateSet('build', 'server', 'client', 'test')]
    [string]$Action,
    [Parameter(Position = 1)]
    [ValidatePattern('^[A-Za-z0-9_-]{1,24}$')]
    [string]$Instance = 'A',
    [string]$ListenAddress = '127.0.0.1',
    [ValidateRange(1, 65535)]
    [int]$Port = 8844,
    [ValidatePattern('^[A-Za-z0-9][A-Za-z0-9.-]{0,252}$')]
    [string]$CertificateName = 'localhost',
    [string]$TrustFile
)

$ErrorActionPreference = 'Stop'

function Invoke-Jdk([string]$Command, [string[]]$Arguments) {
    & $Command @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Command exited with code $LASTEXITCODE" }
}

function Build-Demo {
    New-Item -Force -ItemType Directory 'build/classes' | Out-Null
    $sources = @(Get-ChildItem -Path src -Recurse -Filter '*.java' | ForEach-Object FullName)
    Invoke-Jdk 'javac' (@('--release', '21', '-encoding', 'UTF-8', '-d', 'build/classes') + $sources)
}

function Initialize-Tls([string]$Folder, [string]$Name) {
    New-Item -Force -ItemType Directory $Folder | Out-Null
    $privateStore = Join-Path $Folder 'server.p12'
    $certificate = Join-Path $Folder 'server.cer'
    $trustStore = Join-Path $Folder 'trust.p12'
    $password = 'ocean-demo-store'
    if (!(Test-Path -LiteralPath $privateStore)) {
        $san = 'san=dns:localhost,ip:127.0.0.1'
        $address = $null
        if ([Net.IPAddress]::TryParse($Name, [ref]$address)) {
            if ($Name -ne '127.0.0.1') { $san += ",ip:$Name" }
        } elseif ($Name -ne 'localhost') {
            if ($Name -notmatch '^[A-Za-z0-9.-]+$') { throw 'Invalid certificate DNS name' }
            $san += ",dns:$Name"
        }
        Invoke-Jdk 'keytool' @('-genkeypair', '-alias', 'ocean-demo', '-keyalg', 'EC',
            '-groupname', 'secp256r1', '-validity', '365', '-dname', 'CN=Ocean Fish Demo',
            '-ext', $san, '-storetype', 'PKCS12', '-keystore', $privateStore, '-storepass', $password)
    }
    if (!(Test-Path -LiteralPath $trustStore)) {
        Invoke-Jdk 'keytool' @('-exportcert', '-alias', 'ocean-demo', '-keystore', $privateStore,
            '-storepass', $password, '-file', $certificate)
        Invoke-Jdk 'keytool' @('-importcert', '-noprompt', '-alias', 'ocean-demo', '-file', $certificate,
            '-storetype', 'PKCS12', '-keystore', $trustStore, '-storepass', $password)
    }
}

if ($TrustFile) { $TrustFile = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($TrustFile) }
Push-Location $PSScriptRoot
try {
    if ($Action -in @('build', 'test') -or !(Test-Path 'build/classes/ocean/App.class')) { Build-Demo }
    $version = (Get-Content -Raw VERSION).Trim()
    switch ($Action) {
        'server' {
            $certificateFolder = "demo-data/tls-$CertificateName"
            Initialize-Tls $certificateFolder $CertificateName
            Invoke-Jdk 'java' @('-cp', 'build/classes', 'ocean.App', 'server', $ListenAddress, "$Port",
                'demo-data/server', (Join-Path $certificateFolder 'server.p12'), $version)
        }
        'client' {
            if (!$TrustFile) { $TrustFile = 'demo-data/tls-localhost/trust.p12' }
            Invoke-Jdk 'java' @('-cp', 'build/classes', 'ocean.App', 'client', $Instance,
                "demo-data/local-$Instance", $TrustFile, "$Port", $version)
        }
        'test' {
            Initialize-Tls 'build/test-tls' 'localhost'
            New-Item -Force -ItemType Directory 'build/test-classes' | Out-Null
            Invoke-Jdk 'javac' @('--release', '21', '-encoding', 'UTF-8', '-cp', 'build/classes',
                '-d', 'build/test-classes', 'test/ocean/DemoTest.java')
            Invoke-Jdk 'java' @('-cp', "build/classes$([IO.Path]::PathSeparator)build/test-classes",
                'ocean.DemoTest', 'build/test-tls/server.p12', 'build/test-tls/trust.p12')
        }
    }
} finally {
    Pop-Location
}
