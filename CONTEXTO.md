# Ciclume

Atualizado em 05/12/2026. O objetivo é lançar o primeiro app Android do Matheus e validar se a consulta de escalas tem uso recorrente e potencial de renda extra.

## Ponto de retomada

- A Etapa 5 está implementada. Em **Configurações → Aparência**, o modo de exibição e a identidade cromática são independentes. Emerald, Amethyst, Sapphire e Graphite têm variantes clara e escura. A troca do ícone externo é explícita e está disponível a partir do Android 13.
- A splash verde é intencional. O Android exibe a versão Emerald clara ou escura antes da leitura da identidade salva. A paleta escolhida aparece no primeiro quadro do app, sem tela intermediária ou atraso.
- A Etapa 5.1 migrou a marca de Revez para **Ciclume** após pesquisa preliminar. A disponibilidade jurídica definitiva permanece pendente. O APK de debug e as capturas desta etapa estão em `build/ciclume/`. O Android Lint segue pendente por falta da dependência do Google Maven no cache local.
- Na retomada, validar o APK no **Galaxy S25**. Conferir primeiro se uma atualização preserva a escala existente, se o One UI Home troca e restaura o ícone e se a transição da splash aplica a paleta salva. Depois, verificar TalkBack, feedback tátil e a entrega de lembretes de plantões remarcados com a tela bloqueada.

## O que está pronto

- App em português, offline e sem cadastro. Projeto Kotlin com Jetpack Compose e Material 3. Pacote e identificador atuais: com.example.escaladeplantes. API mínima 26, com java.time.
- A pessoa informa o início de um plantão conhecido com data e hora. Campos aceitam digitação e seletores nativos. A referência é salva localmente e pode ser alterada em Configurações → Editar escala.
- O início se repete a cada dois dias no mesmo horário local. Cada plantão dura 12 horas. Caso-base: de 27/11/2026 às 19h, a ocorrência seguinte é 29/11 às 19h.
- O cartão inicial usa o relógio do aparelho. Mostra **Em plantão** ou **Próximo plantão**, com dia e hora de entrada e saída. Usa Ontem, Hoje ou Amanhã quando aplicável e exibe **Remarcado** se o plantão tiver sido alterado.
- O calendário abre no mês atual, permite navegar entre meses e voltar com Hoje. Os detalhes mostram entrada e saída, com data quando o horário pertence ao dia vizinho. Um plantão noturno que cruza a meia-noite aparece nos dois dias. Se acaba exatamente à meia-noite, o dia seguinte fica sem horas trabalhadas.
- A aparência usa Emerald por padrão. Em Configurações → Aparência, o modo Sistema, Claro ou Escuro é independente das identidades Emerald, Amethyst, Sapphire e Graphite. A grade usa quadrado para **Início**, círculo para **Saída**, traço para **Sem plantão** e losango para **Remarcado**. Em dias sem turno, os detalhes exibem **Sem horas de plantão neste dia**.
- A troca pontual é feita em **Trocar plantão** nos detalhes do dia. O app remarca apenas a ocorrência escolhida, mantém a duração de 12 horas e impede sobreposição. As trocas ficam salvas no aparelho por ciclo. O calendário mostra o início original, a nova entrada e a saída. Em **Editar troca**, é possível mudar o horário novamente ou restaurar o original.

## Decisões e pendências

1. Na retomada, conferir no emulador o fluxo completo de troca e restauração, incluindo o selo no cartão, o losango no dia e a comparação de horários nos detalhes. O cartão e a legenda já foram conferidos visualmente no tema escuro.
2. Próxima funcionalidade sugerida: lembrete opcional e configurável antes do plantão, com atualização ao remarcar ou restaurar. Outras ideias: painel inferior com detalhes do dia, compartilhamento da escala e widget na tela inicial.
3. Validar com três pessoas da escala 12×36. Pedir que comparem o app com a escala oficial e observar por duas semanas se voltam para consultar. Segunda escala e sincronização são possíveis recursos pagos, conforme a demanda.
4. Considerar anúncios com **Google AdMob** se os testes mostrarem uso recorrente.
5. Preparar a publicação na **Google Play**. Revisar o identificador definitivo do app, preparar assinatura, build de lançamento, materiais da ficha e testes no Play Console. Conferir as orientações oficiais vigentes quando essa etapa começar.

## Identidade Ciclume

- O rótulo do Android, o cabeçalho, a prévia de aparência e as boas-vindas usam `app_name`. O Android também usa esse rótulo nas configurações do sistema e nos avisos do aplicativo. A tela de configurações do app, os títulos dos lembretes, o nome do canal e o texto de compartilhamento seguem descritivos.
- O kit atual fica em [`ciclume-brand-kit-v1/`](ciclume-brand-kit-v1/README.md). As assinaturas em Manrope SemiBold e a prancha de prévia usam o novo nome. A geometria do símbolo, as paletas e as camadas adaptativas e monocromáticas vêm do kit original. `revez-brand-kit-v1/` e os artefatos das etapas anteriores documentam a marca da época.
- `RevezHeader`, `RevezSymbol`, `WelcomeToRevez`, `RevezLauncher`, `RevezStartup` e os recursos `revez_*` são identificadores internos de código, log e recursos. Foram preservados para manter a ligação direta com a implementação e a arte existentes. O `applicationId`, os componentes Android, a assinatura configurada no projeto, as chaves de persistência e o ID do canal de lembretes seguem os da versão anterior.

- O símbolo do Brand Kit v1 usa os vetores oficiais em `drawable/revez_symbol_light.xml` e `drawable/revez_symbol_dark.xml`. Ele tem 28 dp no cabeçalho e 48 dp no cartão de boas-vindas, onde aparece uma única vez. O nome e o slogan **Seu tempo, no seu ritmo.** continuam como texto Manrope. As cores e os marcadores da escala seguem o design system Dark Emerald.
- O launcher usa `@mipmap/revez_launcher` para `icon` e `roundIcon` no manifesto. As camadas adaptativas oficiais de fundo e primeiro plano estão disponíveis desde a API 26, mínima do app. A variante da API 33 inclui a camada `monochrome` para launchers com suporte a ícones temáticos. Os PNGs e SVGs mestres continuam no Brand Kit.
- O Android 12 ou posterior exibe a splash nativa definida em `values-v31/revez_startup.xml`. No Android 8 a 11, o tema de abertura exibe os mesmos vetores em um `windowBackground` com camadas. A dependência Jetpack SplashScreen estava indisponível no cache e o ambiente bloqueou o acesso ao Google Maven. A implementação usa a janela de abertura do sistema e termina no primeiro desenho da Activity, sem temporizador.
- Os aliases de `values` e `values-night` escolhem símbolos Emerald de abertura com canvas de 288 dp. A partir da API 31, o modo salvo é sincronizado com o Android para as próximas aberturas. Na primeira abertura após atualizar uma instalação, o sistema pode usar seu próprio tema antes de o processo sincronizar a preferência já salva. Nas APIs 26 a 30, a abertura usa o modo do sistema.

## Personalização de identidade cromática

- `BrandIdentity.kt` associa cada identidade às paletas clara e escura, aos símbolos, aos acentos dos seletores nativos e aos recursos do launcher. `Theme.kt` aplica o esquema Material 3 e os estados da escala com a tipografia Manrope e as formas existentes. No Amethyst, a remarcação usa turquesa para se distinguir do roxo e mantém o losango. O Emerald escuro ganhou contraste nos textos secundários e contornos.
- `AppearanceScreen.kt` reúne modo de exibição, identidades e uma prévia com horários e células do calendário interativas. A prévia usa datas de exemplo identificadas. A restauração retorna ao modo Sistema, à identidade Emerald e ao ícone padrão.
- `SchedulePreferences.kt` continua usando o arquivo `escala` e a chave original `tema`. As novas chaves `identidade_cromatica`, `sincronizar_icone` e `identidade_launcher` têm valores padrão tipados. A aparência é gravada nas próprias chaves. Referência, exceções e lembretes permanecem nos registros existentes.
- As variantes vetoriais em `drawable` preservam coordenadas e transformações dos vetores oficiais. `values/revez_identity.xml` centraliza as cores dos recursos vetoriais e os acentos dos seletores nativos, que usam as superfícies próprias do Android. As versões adaptativas estão em `mipmap-anydpi-v26` e `mipmap-anydpi-v33`. A camada monocromática é compartilhada entre as quatro identidades.
- `LauncherIcons.kt` usa os aliases do manifesto para trocar a entrada do launcher de forma atômica a partir do Android 13. Selecionar uma identidade só atualiza a prévia. **Aplicar ícone** altera o ícone externo se a sincronização estiver ligada. Desligar a sincronização ou restaurar a aparência retorna ao Emerald. A Activity continua disponível para notificações e atalhos explícitos anteriores. No Android 8 a 12, o launcher mantém Emerald. Alguns launchers podem demorar a atualizar o ícone ou exigir que um atalho antigo seja recriado.
- A splash do sistema continua Emerald nos modos claro e escuro, inclusive ao abrir um alias de outra identidade. O Android apresenta essa janela antes de o processo ler a paleta. Assim que as preferências são carregadas, o fundo da Activity e o primeiro quadro do Compose usam a identidade selecionada.

## Verificações pendentes em aparelho físico

- **TalkBack**. Abrir o app, tocar em **Ver detalhes**, navegar pelo calendário e testar os fluxos de troca, folga e extra. Conferir a ordem de foco, a leitura de hoje e da data selecionada, o anúncio dos marcadores e o retorno do foco ao fechar o painel.
- **Feedback tátil**. Testar navegação entre meses, seleção de dia, salvamento de troca e confirmação de folga. Conferir o comportamento com o feedback do sistema ativado e desativado, em um aparelho com vibração.
- **Abertura, launcher e layout**. Conferir início a frio e retomada, modos Claro, Escuro e Sistema, texto ampliado e rotação. Incluir um aparelho entre Android 8 e 11 para a janela de abertura de compatibilidade e outro com Android 12 ou posterior para a splash nativa. No Galaxy S25, conferir a troca e a restauração do ícone no One UI Home, atalhos antigos e a variante temática do sistema. Conferir a transição da splash Emerald para o primeiro quadro com identidade personalizada.
- **Lembrete remarcado**. Com notificações permitidas, remarcar para dentro da antecedência configurada e confirmar o aviso imediato. Remarcar para um horário posterior e conferir o aviso com a tela bloqueada. Registrar a versão do Android, se alarmes exatos estão permitidos e o resultado esperado e observado.
- **Primeiro acesso e edição de escala**. Em uma instalação limpa, concluir as boas-vindas e configurar a escala 12×36. Em uma instalação com dados, confirmar que o app abre no calendário e que trocar e voltar ao ciclo anterior reapresenta as folgas, remarcações e extras guardados.
- **Formulários**. Conferir a prévia de uma troca que atravesse a meia-noite, um plantão extra sobreposto e um intervalo curto que apenas exiba o aviso. O aviso de intervalo usa 6 horas como referência informativa.

## Ambiente e verificação

- Pasta do projeto: C:\Users\Matheus Dias\AndroidStudioProjects\EscalaPlantoes. Android Studio instalado pelo JetBrains Toolbox. O usuário roda e valida pelo emulador. O projeto usa Kotlin e Compose. A primeira versão não prevê dependência própria de NDK.
- O terminal da sessão recebeu acesso negado ao JDK interno do Android Studio. A alternativa que funcionou foi o Microsoft OpenJDK 25.0.5.1 extraído em .gradle/jdk-local e o cache local em .gradle/session-home. O ZIP original foi entregue na raiz do projeto. Esses arquivos são ferramentas locais.
- Rodar no PowerShell, na raiz do projeto.

```powershell
$env:JAVA_HOME = (Get-ChildItem .gradle/jdk-local -Directory | Select-Object -First 1).FullName
$env:GRADLE_USER_HOME = (Resolve-Path .gradle/session-home).Path
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --console=plain --no-daemon '-Pkotlin.compiler.execution.strategy=in-process'
```

- Para reproduzir a recompilação completa que passou após o erro da IDE, acrescentar --rerun-tasks, --no-configuration-cache e '-Pkotlin.incremental=false'. A origem do erro específico da IDE não foi confirmada. Se reaparecer ao rodar no Android Studio, testar Build → Clean Project seguido de Run.
- A configuração local `app` do Android Studio abre `com.example.escaladeplantes.MainActivity` em **Launch → Specified Activity**. O modo **Default Activity** pode escolher `LauncherEmerald` pelo manifesto, mesmo quando o emulador está com o alias de outra identidade ativo. O erro `Activity class ... LauncherEmerald does not exist` foi reproduzido com Amethyst selecionado e a abertura direta de `MainActivity` foi validada via ADB.
- O APK de debug fica em `app/build/outputs/apk/debug/app-debug.apk`. A Etapa 4 passou com 17 testes unitários e 5 instrumentados no emulador API 37. A atualização do APK manteve a configuração do usuário, verificada pelo hash das preferências.
- No emulador API 37, foram conferidos a abertura a frio e com processo ativo, a retomada, as duas variantes da splash, as boas-vindas em perfil limpo e o tema Sistema. O Pixel Launcher exibiu o ícone colorido circular e o ícone temático com cantos arredondados. Também foi conferido o cabeçalho em largura de 320 dp com fonte a 130%. As capturas estão em `build/identidade/`.
- Na Etapa 5, passaram 21 testes unitários e 8 instrumentados no emulador API 37. Os novos testes cobrem os principais pares de contraste WCAG AA, migração, fallback, independência de modo e identidade, preservação da escala, restauração e seleção atômica do launcher. A revisão visual cobriu as oito combinações, o modo Sistema com Sapphire, as duas variantes da splash Emerald com Amethyst selecionado, os quatro ícones no Pixel Launcher, os detalhes de uma remarcação e os diálogos. A tela Aparência foi conferida com fonte a 130%, largura compacta de 320 dp e em paisagem. Capturas em `build/personalizacao/`.
- Na Etapa 5.1, passaram os **21 testes unitários e 8 instrumentados**. O APK `build/ciclume/Ciclume-Etapa5.1-debug.apk` usa a chave de debug que já assinava a instalação e o APK entregue na Etapa 5. A configuração de assinatura do Gradle e a de publicação foram mantidas.
- A instalação via `adb install -r` no Android API 37 preservou o arquivo `escala.xml` byte a byte e manteve ativo o alias `LauncherAmethyst`. A verificação foi repetida sobre o APK da Etapa 5 em um perfil isolado com escala, folga, troca, extra, lembrete e aparência configurados.
- No perfil isolado, a notificação de plantão remarcado exibiu Ciclume e abriu o aplicativo. A prévia interativa respondeu à seleção de um dia remarcado e as duas opções de compartilhamento foram conferidas no seletor do Android.
- As oito combinações de modo Claro e Escuro com Emerald, Amethyst, Sapphire e Graphite foram verificadas na tela inicial, com conferência das cores de fundo renderizadas. Os quatro ícones foram conferidos no Pixel Launcher, e as boas-vindas Ciclume foram abertas em um perfil sem escala configurada. Permanecem pendentes a validação em aparelho físico e a entrega de lembretes com a tela bloqueada.
- O Android Lint foi executado novamente com `:app:lintDebug`. A análise ficou pendente porque o acesso ao Google Maven foi bloqueado e `com.android.tools.lint:lint-gradle:32.5.3` não estava no cache local.
- A versão instalada no emulador usava uma assinatura diferente da gerada no terminal. A atualização preservou os dados ao assinar uma cópia temporária do APK com a chave de debug em %USERPROFILE%\.android\debug.keystore e instalar essa cópia com `adb install -r`.
- Arquivos principais em `app/src/main/java/com/example/escaladeplantes`: `MainActivity.kt` para navegação e tema, `ShiftCalendar.kt` para o calendário e `ShiftSchedule.kt` para a regra de escala. Os tokens de identidade ficam em `ui/theme/BrandIdentity.kt`.
