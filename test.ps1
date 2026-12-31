$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$jbr = if ($env:JBR_HOME) { $env:JBR_HOME } else { 'C:\Program Files\Android\Android Studio\jbr' }
$tests = Get-ChildItem tests/*.java
$src = 'SenderTopic','TopicModel','AiMode','AiText','AllowNumbers','BrandIndex','Directory','Features','HintPolicy','HistoryPlan','Keywords','Rules','Scope' | ForEach-Object { "src/$_.java" }
& "$jbr/bin/javac.exe" -encoding UTF-8 -d build/tests $src $tests.FullName
if ($LASTEXITCODE) { throw 'javac' }
foreach ($test in $tests) {
    & "$jbr/bin/java.exe" -cp build/tests "cn.oneuiplus.sms.$($test.BaseName)"
    if ($LASTEXITCODE) { throw $test.Name }
}
