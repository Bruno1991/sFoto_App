# sFoto

Câmera de campo para Android: foto e vídeo com **carimbo** de UTM, coordenadas, altitude, azimute, data e hora e, com
internet, o endereço. O carimbo sai gravado na imagem e no vídeo. Funciona sem internet; sem ela, o carimbo sai sem o
endereço.

**Instalar:** baixe o [sFoto.apk](https://github.com/Bruno1991/s_Foto_App/releases/latest/download/sFoto.apk) da última
[Release](https://github.com/Bruno1991/s_Foto_App/releases/latest). Na primeira vez, o Android pede para permitir "instalar
apps desconhecidos". Depois, o próprio app avisa quando sai versão nova (a partir da 1.0.1).

## Como funciona

O app abre direto na câmera. O carimbo aparece na tela enquanto você enquadra e sai igual na foto e no vídeo.

- **Câmera**: foto na maior resolução do aparelho, ou vídeo MP4. Há flash, câmera frontal, zoom de pinça, foco no toque
  e grade 3×3.
- **Galeria**: fotos e vídeos do app, com os metadados de cada um e a rota até o ponto da foto no Google Maps. Tocar e
  segurar seleciona vários para compartilhar ou mandar para a lixeira.
- **Lixeira**: o que foi apagado fica 30 dias, dá para restaurar e depois some sozinho.
- **Configurações**: o que aparece no carimbo, seu nome, a posição, a cor, o fundo de alto contraste e uma logo. No fim,
  **Atualização do app**: procurar, baixar e instalar a versão nova.
- **Atualização**: ao abrir, com internet, o app confere a última Release (um ponto na engrenagem avisa). A cada 6 h, no
  Wi-Fi, ele baixa sozinho e uma notificação avisa que está pronto; instalar é sempre com um toque seu.

Os arquivos ficam em `Pictures/sFoto` e `Movies/sFoto`, com o GPS também no EXIF da foto. Nada sai do celular a não ser
o que você compartilhar; a internet só é usada para o endereço e para procurar atualização.

## Desenvolvimento

App Android nativo (Kotlin, Jetpack Compose, CameraX). JDK 17 e Android SDK 35.

```bash
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk (br.saile.sfoto.debug)
./gradlew :app:testDebugUnitTest    # testes JUnit
./gradlew :app:lintDebug
./gradlew :app:assembleRelease      # assinado com as variáveis SFOTO_* de C:\dev\.env
python tools/publicar.py "o que mudou"   # Release com sFoto.apk e o manifesto assinado
```

## Créditos

© Saile Repo. Desenvolvimento: Elias Bruno Silva e Claude Code. Veio do sFoto do sHub.
