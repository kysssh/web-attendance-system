[CmdletBinding()]
param(
    [string]$JavaHome,
    [string]$MavenHome
)

$backendRoot = Split-Path -Parent $PSScriptRoot
$repositoryRoot = Split-Path -Parent $backendRoot
$toolsDirectory = Join-Path $repositoryRoot '.dev-tools'

if (-not $JavaHome) {
    $JavaHome = Join-Path $toolsDirectory 'jdk-21'
    if (-not (Test-Path -LiteralPath $JavaHome -PathType Container)) {
        $JavaHome = $env:JAVA_HOME
    }
}

if (-not $JavaHome) {
    throw 'Indica la ruta a un JDK 21 con -JavaHome.'
}

$JavaHome = (Resolve-Path -LiteralPath $JavaHome -ErrorAction Stop).ProviderPath
$javaBin = Join-Path $JavaHome 'bin'
$javaReleaseFile = Join-Path $JavaHome 'release'
if (-not ((Test-Path -LiteralPath (Join-Path $javaBin 'java.exe') -PathType Leaf) -and
          (Test-Path -LiteralPath (Join-Path $javaBin 'javac.exe') -PathType Leaf) -and
          (Test-Path -LiteralPath $javaReleaseFile -PathType Leaf) -and
          (Select-String -LiteralPath $javaReleaseFile -Pattern '^JAVA_VERSION="21(?:[.+-]|")' -Quiet))) {
    throw 'La ruta indicada debe contener un JDK 21 con java.exe y javac.exe.'
}

$toolPaths = @($javaBin)
if ($MavenHome) {
    $mavenBin = Join-Path (Resolve-Path -LiteralPath $MavenHome -ErrorAction Stop).ProviderPath 'bin'
    if (-not (Test-Path -LiteralPath (Join-Path $mavenBin 'mvn.cmd') -PathType Leaf)) {
        throw 'La ruta indicada debe contener bin\mvn.cmd.'
    }
    $toolPaths += $mavenBin
} else {
    $cachedMavenPattern = Join-Path $env:USERPROFILE '.m2\wrapper\dists\apache-maven-3.9.11-bin\*\apache-maven-3.9.11\bin\mvn.cmd'
    $cachedMaven = Get-Item -Path $cachedMavenPattern -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cachedMaven) {
        $toolPaths += $cachedMaven.DirectoryName
    }
}

$env:JAVA_HOME = $JavaHome
$currentPaths = $env:Path -split ';' | Where-Object { $_ -and $_ -notin $toolPaths }
$env:Path = ($toolPaths + $currentPaths) -join ';'

$env:MAVEN_USER_HOME = Join-Path $toolsDirectory 'maven'
$mavenRepository = Join-Path $env:MAVEN_USER_HOME 'repository'
$repositoryOption = '"-Dmaven.repo.local={0}"' -f $mavenRepository
if (-not "$env:MAVEN_OPTS".Contains($repositoryOption)) {
    $env:MAVEN_OPTS = "$env:MAVEN_OPTS $repositoryOption".Trim()
}
