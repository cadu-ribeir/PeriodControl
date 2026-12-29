# PeriodControl

Aplicativo open-source e focado em privacidade para acompanhamento do ciclo menstrual, previsão de período fértil e registro diário de sintomas. Seus dados ficam 100% sob seu controle (sem nuvem).

## O que o app faz

- **Hoje**: dias que faltam para a menstruação, atraso, período fértil e ovulação provável.
- **Calendário**: toque em um dia para registrar o início (com intensidade), marcar o fim ou anotar sintomas. Uma menstruação sem fim fica em aberto, contando os dias.
- **Previsão**: usa a mediana dos últimos 6 ciclos e das últimas 6 durações. Com menos de 3 registros, os valores do cadastro também entram na conta.
- **Análise por idade**: avisa quando o ciclo foge do comum para a idade.
- **Lembretes**: por volta das 9h, sobre período fértil, menstruação chegando, atraso ou fim em aberto.
- **Backup**: arquivo protegido por senha, que você envia ou guarda onde quiser.
- Modo claro e escuro.

> As datas são estimativas. O app não é método contraceptivo nem substitui avaliação médica.

## Privacidade

- O app não tem a permissão `INTERNET`: não há como enviar dados por conta própria.
- A única permissão solicitada é a de notificações. `RECEIVE_BOOT_COMPLETED` é concedida na instalação e serve para reagendar os lembretes após reiniciar.
- O backup automático do Android (Google Drive) está desligado.
- O arquivo de backup usa AES-256-GCM, com chave derivada da senha (PBKDF2, 600 mil iterações). Sem a senha, não há como recuperá-lo.

## Compilar pelo terminal

Não é preciso Android Studio. Você precisa do **JDK 21** e do **Android SDK** (plataforma 37.2 e build-tools 36.0.0).

1. Aponte o JDK. No PowerShell, para a sessão atual: `$env:JAVA_HOME = "C:\caminho\do\jdk-21"`
2. Crie `local.properties` na raiz com o caminho do SDK: `sdk.dir=C\:\\caminho\\do\\Android\\Sdk`
3. Rode, no Windows (em Linux e macOS, use `sh gradlew`):

```powershell
.\gradlew.bat assembleDebug       # APK completo, para desenvolvimento
.\gradlew.bat assembleRelease     # APK reduzido e otimizado pelo R8
.\gradlew.bat testDebugUnitTest   # testes
.\gradlew.bat lintDebug           # análise estática
```

Os APKs saem em `app/build/outputs/apk/debug` e `app/build/outputs/apk/release`, e são versionados no git. A versão fica em `appVersion` e `versionCode`, em `app/build.gradle.kts`; aumente as duas a cada publicação.

### Assinar o release

O Android só instala APKs assinados. Crie a chave uma vez, **fora do repositório**:

```powershell
& "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -v -keystore C:\caminho\seguro\periodcontrol.jks -alias periodcontrol -keyalg RSA -keysize 4096 -validity 10000
```

Copie `keystore.properties.example` para `keystore.properties` e preencha. Esse arquivo e as chaves são ignorados pelo git. Guarde uma cópia da chave: sem ela, não é possível publicar atualizações para quem já instalou o app.

## Estrutura

| Pasta | Conteúdo |
| --- | --- |
| `domain` | Cálculos do ciclo, análise por idade, regras e lembretes, sem dependência de Android |
| `data` | Room, repositório e backup criptografado |
| `notifications` | Agendamento e exibição dos lembretes |
| `ui` | Telas em Jetpack Compose |

As faixas por idade seguem a FIGO (2018) para adultos e o ACOG (Committee Opinion 651) para adolescentes; veja `AgeAnalysis.kt`.
