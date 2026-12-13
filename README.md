# FF Visual Assist — protótipo Android

Este projeto cria um painel flutuante Android e captura a tela após a confirmação explícita do usuário.

## O que já faz
- Solicita a permissão Android de captura de tela (MediaProjection).
- Solicita a permissão de sobreposição (painel flutuante).
- Exibe número de quadros e um índice simples de mudança visual entre quadros.
- Processa amostras de pixels localmente.

## Limitação importante
O protótipo **não identifica personagens, inimigos ou hitboxes**. O índice de mudança visual não é um detector de pessoas. Para identificação real, é necessário integrar e validar um modelo de visão computacional treinado para as imagens do jogo. Também não move a mira nem injeta comandos no Free Fire.

## Compilar
Abra a pasta no Android Studio e compile com Gradle (JDK 17, Android SDK 35). Este ZIP contém o código-fonte, não um APK compilado.
