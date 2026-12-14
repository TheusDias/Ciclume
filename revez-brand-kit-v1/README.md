# Revez — Brand Kit v1.0

Versão vetorial de implementação, sujeita à aprovação visual do fundador. O símbolo foi redesenhado a partir dos boards conceituais, não extraído pixel a pixel. A geometria é simétrica por rotação de 180°. A assinatura tipográfica usa Inter Display SemiBold convertida em contornos; o aplicativo continua usando Manrope. Nenhum arquivo de fonte é distribuído neste kit.

## Estrutura
- `svg`: arquivos mestres transparentes e ícone de fundo integral. `logo-light.svg` tem texto claro para FUNDO ESCURO; `logo-dark.svg` tem texto escuro para FUNDO CLARO. `logo.svg` é igual ao primeiro. `logo-white.svg` e `logo-black.svg` são monocromáticos. `symbol-on-light.svg` tem contraste reforçado para fundo claro.
- `png`: exports, ícone 1024×1024 e versão de loja 512×512. Ícone sem borda arredondada aplicada: o sistema e a loja cuidam da máscara. Camadas adaptativas transparentes/opaques conforme finalidade, 432×432 (4×108dp).
- `android`: recursos XML de referência para VectorDrawable e adaptive-icon. São exemplos de integração, ainda não compilados em seu projeto.
- `design-tokens.json`: tokens de marca complementares ao tema existente, não substituição automática do design system.
- `referencias`: boards previamente aprovados como referência estética. Não usar como componentes.

## Integração Android (Codex)
1. Inspecionar a arquitetura, Gradle, minSdk/targetSdk e os recursos atuais. Preservar applicationId, assinatura, persistência, notificações e lógica de escala.
2. Cabeçalho e boas-vindas: usar símbolo nativo `revez_symbol_dark.xml` em fundo escuro e `revez_symbol_light.xml` em fundo claro. Para o nome em Manrope, manter o texto atual, alinhando com o símbolo. Alternativamente, usar o lockup completo como imagem, com descrição de acessibilidade adequada e sem texto duplicado. Não ampliar a altura do cabeçalho.
3. Launcher: integrar camadas foreground/background/monochrome em drawable e adaptar os recursos mipmap-anydpi-v26/v33 de acordo com SDK e configuração existente. Manter fallback para versões anteriores, validar máscaras circular e squircle, ícones temáticos e referências icon/roundIcon no manifesto. O arquivo de adaptive-icon é referência: ajustar a distribuição por versão conforme necessário.
4. Splash: utilizar a API SplashScreen nativa/compatível, com cor opaca igual à superfície inicial do tema e símbolo vetorial adequado. Os recursos `revez_splash_dark.xml` e `revez_splash_light.xml` têm canvas 288dp para ícone sem fundo separado. Não adicionar timer, Activity extra, logo duplicado ou atraso artificial. Se o tema persistido difere do sistema, minimizar o flash de cor sem bloquear o início.
5. Onboarding: usar o símbolo e manter fluxo, tipografia e comportamento já entregues. Não implementar compartilhamento em imagem nesta etapa.
6. Validar build, testes anteriores, abertura fria/quente, temas, launcher, splash e telas compactas/fonte ampliada. Testar também em dispositivo físico, quando possível. A pendência de Android Lint, TalkBack, vibração e notificações deve continuar registrada até validação real.

## Fontes técnicas
- https://developer.android.com/develop/ui/compose/system/icon_design_adaptive
- https://developer.android.com/develop/ui/views/launch/splash-screen

## Limitações
Este kit não confirma disponibilidade do nome, exclusividade visual, registro de marca ou requisitos finais de publicação. Os arquivos XML não foram compilados com o Gradle do Revez; revisar a integração antes de lançar. As cores de status, fontes e dimensões do app devem continuar vindo do tema já validado.
