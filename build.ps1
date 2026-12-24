# Compila o APK mantendo downloads e caches no disco D.
# Uso: .\build.ps1            (testes + APK)
#      .\build.ps1 <tarefas>  (qualquer tarefa do Gradle)
$env:GRADLE_USER_HOME = 'D:\Dev\gradle'
$env:ANDROID_HOME = 'D:\Dev\android-sdk'
$env:ANDROID_USER_HOME = 'D:\Dev\gradle\android'

# O @() mantém lista mesmo com uma tarefa só; sem ele o nome seria quebrado letra por letra.
$tasks = @(if ($args.Count) { $args } else { ':app:testDebugUnitTest', ':app:assembleDebug', ':lite:assembleDebug' })
& "$PSScriptRoot\gradlew.bat" -p $PSScriptRoot @tasks --console=plain
exit $LASTEXITCODE
