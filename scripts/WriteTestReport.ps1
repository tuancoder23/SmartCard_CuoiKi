$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$reports=@(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'target/surefire-reports') -Filter 'TEST-*.xml')
if($reports.Count -eq 0) {throw 'No JUnit XML; run tests before generating the report'}
$lines=[System.Collections.Generic.List[string]]::new()
$lines.Add('# Kết quả tự động Host / jCardSim')
$lines.Add('')
$lines.Add(('Tạo từ JUnit XML lúc {0:u}. Không bao gồm JCIDE/JAVACOS hoặc thẻ vật lý.' -f (Get-Date).ToUniversalTime()))
$lines.Add('')
$lines.Add('| Nhóm | Tổng | PASS | FAIL/ERROR | SKIP |')
$lines.Add('|---|---:|---:|---:|---:|')
$total=0;$failed=0;$skipped=0
$cases=[System.Collections.Generic.List[string]]::new()
foreach($report in $reports) {
    $xml=[xml](Get-Content -LiteralPath $report.FullName -Encoding UTF8)
    $suite=$xml.testsuite;$count=[int]$suite.tests;$bad=[int]$suite.failures+[int]$suite.errors;$skip=[int]$suite.skipped
    $total+=$count;$failed+=$bad;$skipped+=$skip
    $lines.Add(('| {0} | {1} | {2} | {3} | {4} |' -f $suite.name,$count,($count-$bad-$skip),$bad,$skip))
    foreach($case in $suite.testcase) {
        $result='PASS'
        if($case.SelectSingleNode('failure') -or $case.SelectSingleNode('error')) {$result='FAIL'}
        if($case.SelectSingleNode('skipped')) {$result='SKIP'}
        $cases.Add(('| {0} | {1} | {2} |' -f $suite.name,$case.name.Replace('|','/'),$result))
    }
}
$lines.Add(('| **Tổng** | **{0}** | **{1}** | **{2}** | **{3}** |' -f $total,($total-$failed-$skipped),$failed,$skipped))
$lines.Add('');$lines.Add('## Chi tiết từng ca');$lines.Add('');$lines.Add('| Nhóm | Tên kiểm thử | Kết quả |');$lines.Add('|---|---|---|')
$lines.AddRange($cases)
$lines.Add('');$lines.Add('Nguồn: `target/surefire-reports/TEST-*.xml`. Test-only reflection mô phỏng lỗi bộ nhớ; không có debug APDU trong CAP.')
$lines | Set-Content -LiteralPath (Join-Path $projectRoot 'docs/TEST_RESULTS_GENERATED.md') -Encoding UTF8
Write-Output ('PASS={0}; FAIL/ERROR={1}; SKIP={2}; TOTAL={3}' -f ($total-$failed-$skipped),$failed,$skipped,$total)
if($failed -gt 0) {throw 'There are failing tests; report is not a release approval'}
