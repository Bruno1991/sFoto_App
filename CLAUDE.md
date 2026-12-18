# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

App Android nativo "sFoto" (dono: Saile Repo, pacote `br.saile.sfoto`): câmera com carimbo (UTM, GEO, altitude, azimute,
data e hora, endereço), galeria, lixeira de 30 dias e configurações do carimbo. Textos, docs e commits em pt-BR.
**Publicar (push, Release) só com OK do usuário.**

Veio do sFoto do sHub (`../s_Hub_App/android/feature/camera` e as peças de `core/` e `data/device` que ele usa), copiado
em 18/12/2026. O sHub continua com o dele até o Bruno tirar (o sHub vai sumir no futuro); **não** é mais o hub
Ferramentas de Campo (`s_HFC_App`): essa ideia foi desfeita (a versão web está no branch `arquivo/web`, e a câmera no
kit, no branch `arquivo/sfoto-no-kit` do `s_HFC_App`).

## Comandos

No Git Bash, com `JAVA_HOME=/c/dev/jdk-17.0.2`:

```
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease      # precisa das variáveis SFOTO_* (sem elas sai sem assinatura)
```

Publicar (só com OK): suba `versionCode` (major*10000 + minor*100 + patch) e `versionName` em `app/build.gradle.kts`,
faça o commit e rode `python tools/publicar.py "o que mudou"` (testes, lint, APK assinado, manifesto assinado, tag
`vX.Y.Z`, push e Release com `sFoto.apk`, `app_manifest.json` e `app_manifest.json.sig`). Teste o APK de release no A23
antes. Repo público Bruno1991/s_Foto_App (só `main`; os branches `arquivo/*` ficam locais).

## Estrutura (`app/src/main/kotlin/br/saile/sfoto`)

- `MainActivity.kt`: abre `CameraScreen`; voltar na câmera fecha o app.
- `camera/`: o sFoto do sHub (Compose): `CameraScreen` com as páginas câmera, galeria e configurações; `CameraCapture`
  (foto e vídeo), `StampPainter`/`StampText` (carimbo), `MediaRepository` (MediaStore, EXIF, `AddressResolver`),
  `MediaTrash`/`MediaIndex` (lixeira), `PhotoPrefs` (SharedPreferences).
- `atualizacao/`: a atualização do app, no modelo do sHub (`Atualizador`, `Baixador`, `ManifestVerifier`, `Instalador`,
  `TrabalhoAtualizacao`, estado em `Atualizacoes`, tela em `CartaoAtualizacao`): o app lê `releases/latest/download/app_manifest.json` (+ `.sig`) do GitHub, confere a assinatura ECDSA
  P-256 com `config/manifest_public_key.txt` (embutida no `BuildConfig`), baixa `releases/download/vX.Y.Z/sFoto.apk` com
  retomada e SHA-256 e entrega ao instalador. Ao abrir: qualquer internet; a cada 6 h (WorkManager): só Wi-Fi sem
  cobrança, baixa sozinho e notifica. Diferença do sHub: sem Worker (lê a Release pública direto) e o download segue o
  redirecionamento do GitHub. O cartão fica no fim de Configurações; um ponto na engrenagem avisa versão nova.
- `geo/` (UTM, distância), `aparelho/` (GPS, bússola, rota, `Internet`), `comum/` (formatos), `ui/` (tema, tela de
  configurações), vindos do núcleo do sHub e reduzidos ao que o sFoto usa (limpeza de 18/12/2026).

## Regras

- Endereço pelo Geocoder com internet validada em qualquer rede (Wi-Fi ou dados móveis), decisão do Bruno. O sFoto não
  tem banco de endereços (o `place`/`OfflinePlace` do sHub foi removido): o Geocoder é consultado em qualquer lugar.
- Arquivos: `sFoto_yyyyMMdd_HHmmss_SSS.jpg` e `sFoto_VID_...mp4`, em `Pictures/sFoto` e `Movies/sFoto`.
- Correção que também valha para o sHub: o sHub tem a própria cópia, e cada uma é mudada no seu repositório.
- Testes no Galaxy A23 (`adb -s RX8TA06NC3W`): o celular pode estar na mão do Bruno; print antes de cada toque.

Chave de publicação dos manifestos: `C:\dev\.secrets\sfoto-manifest-signing.pem` (a pública em
`config/manifest_public_key.txt`). **Perdê-la impede o aviso de atualização** (os aparelhos só aceitam manifestos dela;
trocar de chave: acrescente a nova no arquivo, publique um app com as duas e só depois assine com a nova).

Assinatura: variáveis `SFOTO_KEYSTORE_FILE`, `SFOTO_KEYSTORE_PASSWORD`, `SFOTO_KEY_ALIAS`, `SFOTO_KEY_PASSWORD` em
`C:\dev\.env`, chave em `C:\dev\.secrets\sfoto-release.jks` (criada em 18/12/2026). **Perder a chave impede atualizar os celulares.**
