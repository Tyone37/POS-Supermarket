param([switch]$ShowBrowser)
$ErrorActionPreference = 'Stop'
if (-not $env:POS_AUTOMATION_DB_PASSWORD) { throw 'Set POS_AUTOMATION_DB_PASSWORD before running.' }
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../../../..')).Path
Push-Location $repoRoot
try {
    & (Join-Path $PSScriptRoot 'Setup-Sprint2MySql.ps1')
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $build = "target/sprint2-$stamp"
    $evidence = "target/automation-evidence/$stamp"
    # A fresh build directory prevents deleted coupon classes from a previous build being loaded.
    $arguments = @('-B', '-Pautomation', '-Dtest=Sprint2*Test',
        "-Dautomation.headless=$((-not $ShowBrowser).ToString().ToLowerInvariant())",
        "-Dautomation.build.directory=$build", "-Dautomation.evidence.dir=$evidence",
        'test-compile', 'resources:resources', 'surefire:test')
    & mvn.cmd @arguments
    $testExit = $LASTEXITCODE
    $rows = @(Get-ChildItem "$build/surefire-reports/TEST-pos.automation.Sprint2*Test.xml" -ErrorAction SilentlyContinue | ForEach-Object {
        [xml]$report = Get-Content -LiteralPath $_.FullName -Raw
        [pscustomobject]@{ Function=$report.testsuite.name; Tests=[int]$report.testsuite.tests;
            Passed=([int]$report.testsuite.tests-[int]$report.testsuite.failures-[int]$report.testsuite.errors-[int]$report.testsuite.skipped);
            Failures=[int]$report.testsuite.failures; Errors=[int]$report.testsuite.errors; Skipped=[int]$report.testsuite.skipped }
    })
    if ($rows.Count) {
        $rows | ConvertTo-Json -Depth 4 | Set-Content "$build/results.json" -Encoding utf8
        $rows | Format-Table -AutoSize
    }
    Write-Output "Build and reports: $build; evidence: $evidence"
    if ($testExit -eq 0 -and $rows.Count -ne 5) { throw "Expected reports from exactly five test classes, found $($rows.Count)." }
} finally { Pop-Location }
exit $testExit