param([string]$MySqlPath)

$ErrorActionPreference = 'Stop'
$testDatabase = 'pos_sprint2_automation'
if (-not $env:POS_AUTOMATION_DB_PASSWORD) {
    throw 'Set POS_AUTOMATION_DB_PASSWORD before setup. Do not put credentials in source code.'
}
if (-not $MySqlPath) {
    $command = Get-Command mysql.exe -ErrorAction SilentlyContinue
    if ($command) { $MySqlPath = $command.Source }
    else { $MySqlPath = Join-Path $env:ProgramFiles 'MySQL/MySQL Server 8.0/bin/mysql.exe' }
}
if (-not (Test-Path -LiteralPath $MySqlPath)) { throw 'mysql.exe not found; supply -MySqlPath.' }
$dbHost = if ($env:POS_AUTOMATION_DB_HOST) { $env:POS_AUTOMATION_DB_HOST } else { '127.0.0.1' }
$dbPort = if ($env:POS_AUTOMATION_DB_PORT) { $env:POS_AUTOMATION_DB_PORT } else { '3306' }
$dbUser = if ($env:POS_AUTOMATION_DB_USERNAME) { $env:POS_AUTOMATION_DB_USERNAME } else { 'root' }

function Invoke-TestSql([string]$Query, [string]$InputFile, [switch]$UseTestDatabase) {
    $start = [Diagnostics.ProcessStartInfo]::new($MySqlPath)
    $start.UseShellExecute = $false
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    $start.RedirectStandardInput = $true
    $start.StandardInputEncoding = [Text.UTF8Encoding]::new($false)
    $start.Environment['MYSQL_PWD'] = $env:POS_AUTOMATION_DB_PASSWORD
    foreach ($value in @('-h', $dbHost, '-P', $dbPort, '-u', $dbUser,
            '--default-character-set=utf8mb4', '--batch', '--skip-column-names')) {
        $start.ArgumentList.Add($value)
    }
    if ($UseTestDatabase) { $start.ArgumentList.Add($testDatabase) }
    if ($Query) { $start.ArgumentList.Add('-e'); $start.ArgumentList.Add($Query) }
    $process = [Diagnostics.Process]::Start($start)
    if ($InputFile) { $process.StandardInput.Write([IO.File]::ReadAllText($InputFile)) }
    $process.StandardInput.Close()
    $output = $process.StandardOutput.ReadToEnd()
    $errorText = $process.StandardError.ReadToEnd()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw "MySQL setup failed: $errorText" }
    return $output.Trim()
}

# Only this fixed test database can be created/imported or migrated. Never use pos.
Invoke-TestSql -Query "CREATE DATABASE IF NOT EXISTS $testDatabase CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;" | Out-Null
$count = [int](Invoke-TestSql -Query "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$testDatabase';")
if ($count -eq 0) {
    Invoke-TestSql -InputFile (Join-Path $PSScriptRoot 'mysql-schema.sql') -UseTestDatabase | Out-Null
    $count = [int](Invoke-TestSql -Query "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$testDatabase';")
    Write-Output "Created $testDatabase with $count tables; no data copied from pos."
} else {
    Write-Output "Reusing $testDatabase ($count tables); schema not overwritten. Hibernate will validate it."
}

# PR46 removed coupons. Migrate only these obsolete objects in the disposable test database.
$oldForeignKey = [int](Invoke-TestSql -Query "SELECT COUNT(*) FROM information_schema.REFERENTIAL_CONSTRAINTS WHERE CONSTRAINT_SCHEMA='$testDatabase' AND TABLE_NAME='orders' AND CONSTRAINT_NAME='fk_order_coupon';")
if ($oldForeignKey) { Invoke-TestSql -Query 'ALTER TABLE orders DROP FOREIGN KEY fk_order_coupon;' -UseTestDatabase | Out-Null }
$oldCouponId = [int](Invoke-TestSql -Query "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='$testDatabase' AND TABLE_NAME='orders' AND COLUMN_NAME='coupon_id';")
if ($oldCouponId) { Invoke-TestSql -Query 'ALTER TABLE orders DROP COLUMN coupon_id;' -UseTestDatabase | Out-Null }
Invoke-TestSql -Query 'DROP TABLE IF EXISTS coupons;' -UseTestDatabase | Out-Null
Write-Output "PR46 schema migration verified in $testDatabase only."