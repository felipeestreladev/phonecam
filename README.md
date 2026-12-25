<p align="center">
  <img src="docs/og.png" alt="PhoneCam: sua encomenda chegou e você viu do sofá" width="100%">
</p>

<h1 align="center">Cansou de ficar esperando na janela pra ver se a encomenda chegou?</h1>

<p align="center">
  Deixe o <b>celular velho</b> na janela no seu lugar.<br>
  Ele vigia, você assiste com som, de qualquer canto da casa.
</p>

<p align="center">
  <a href="https://felipeestreladev.github.io/phonecam/"><b>🌐 Ver o site</b></a> &nbsp;·&nbsp; <a href="../../releases/latest"><b>⬇️ Baixar o PhoneCam</b></a>
</p>

https://github.com/user-attachments/assets/ab42e0b1-332d-4b86-bff9-a17a08baa81e

<p align="center"><sub>▶️ Veja como funciona em 1 minuto e 20 segundos. Ligue o som.</sub></p>

---

## Você conhece essa cena

O aplicativo diz **"saiu para entrega"**. Você não toma banho. Não liga o liquidificador. Corre pra janela
a cada barulho de moto. E o entregador aparece justamente nos dois minutos em que você saiu de perto.

Com o **PhoneCam**, quem fica na janela é o celular que estava parado na gaveta. Você vai cuidar da vida e,
quando quiser saber, olha na tela: do outro celular, do notebook, do computador.

## Pronto em 3 passos

<p align="center"><img src="docs/passos.png" alt="Ponha o celular na janela, pegue o código e assista" width="100%"></p>

## Por que você vai gostar

| | |
|---|---|
| 📱 **Aproveita o que você já tem** | Funciona em Android **4.1 ou mais novo**. Não precisa comprar câmera. |
| 🔊 **Imagem e som** | Ouça o interfone, o portão, o cachorro. |
| 👨‍👩‍👧 **A casa toda assiste** | Várias telas ao mesmo tempo. |
| 🔄 **Imagem do seu jeito** | Gire no celular-câmera (vale para todos) ou só na sua tela, em pé ou deitado. O ajuste fica guardado. |
| 📋 **Várias câmeras salvas** | Dê um nome a cada uma, veja quais estão no ar e abra com um toque. |
| 🌐 **Sem instalar em quem assiste** | Abriu o navegador, digitou o endereço e o código, está vendo. |
| 🔒 **Só entra quem tem o código** | 6 números. Cinco erros seguidos bloqueiam o aparelho por 1 minuto. |
| 🏠 **Fica dentro de casa** | Sem conta, sem nuvem, sem mensalidade. Nada sai da sua rede. |
| 🔁 **Religa sozinho** | O app fechou ou o celular reiniciou? A vigia volta, se a opção estiver ligada. |
| 🔄 **Troca de câmera** | Traseira ou frontal, escolhida no celular que vigia. |

## Do computador

<p align="center"><img src="docs/computador.png" alt="Assistindo pelo navegador do computador" width="100%"></p>

## Do celular

<p align="center"><img src="docs/celular.png" alt="Tela de entrada e vídeo ao vivo no navegador do celular" width="85%"></p>

## No celular que vigia

<p align="center"><img src="docs/app.png" alt="Aplicativo: tela inicial e modo câmera" width="85%"></p>

## E aquele Android bem antigo?

Também serve. O **PhoneCam Lite** tem só 1 MB e roda do Android 4.1 ao 7.1.

<p align="center"><img src="docs/antigo.png" alt="PhoneCam Lite rodando em um Android 4.4" width="100%"></p>

<sub>As cenas de rua são ilustrações. Nas telas de emulador, o quadriculado é a câmera simulada.</sub>

## Qual baixar

| Seu celular | Arquivo |
|---|---|
| Android 8 ou mais novo | `PhoneCam.apk` |
| Android 4.1 a 7.1 | `PhoneCam-Lite.apk` |

Os dois conversam entre si: um pode vigiar e o outro assistir, em qualquer combinação.

1. Baixe o arquivo em [**Releases**](../../releases/latest) pelo próprio celular.
2. Abra e permita a instalação de "fontes desconhecidas".
3. Toque em **Usar como câmera**.

**Dica para vigiar a entrega:** deixe o celular na tomada, apoiado na janela, com a lente encostada no vidro
pra não refletir. Ligue o **Religar sozinho**.

## O que ele não faz

Pra você não se enganar:

- **Não funciona fora de casa.** Os aparelhos precisam estar na mesma rede Wi-Fi (ou no roteador do próprio
  celular).
- **Não grava** vídeo. É ao vivo.
- **Não avisa** quando alguém chega. Você olha quando quiser.
- **iPhone não serve de câmera.** O PhoneCam é para Android.

## Segurança

Use na **sua** rede Wi-Fi, com senha. O código de acesso viaja sem criptografia dentro da rede local.
Com o PhoneCam vigiando e um app ou navegador atual assistindo, imagem e som vão criptografados
(WebRTC). Com o Lite (de qualquer lado) ou num navegador antigo, **não são criptografados**. Não abra a porta 5159 no roteador para a internet.

## Perguntas rápidas

**Precisa de internet?** Não. Precisa só do Wi-Fi.

**Posso apagar a tela do celular que vigia?** Pode. Ele continua vigiando.

**Gasta muita bateria?** Gasta. Deixe na tomada.

**Em que aparelhos foi testado?** Testes automáticos em emuladores com Android 4.1, 4.4 e 16, e uso real
em um Motorola Edge 60 assistido por um computador. Assistir pelo Safari (iPhone) e pelo Firefox ainda
não foi testado.

---

## Para quem programa

| Pasta | O que é |
|---|---|
| `app/` | App principal: Kotlin, Jetpack Compose e WebRTC (Android 8+) |
| `lite/` | App leve para Android 4.1 a 7.1: Views, Camera1 e AudioRecord |
| `comum/` | Código dividido entre os dois: código de acesso, busca na rede, protocolo simples e a página do navegador |
| `DESIGN.md` | Identidade visual |

Precisa de JDK 21 e do Android SDK 36.

```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease :lite:assembleRelease
```

Testes dentro de um aparelho ou emulador (o primeiro do Lite ao Android 4.1):

```bash
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb install -r -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.phonecam.app.ServerTest com.phonecam.app.test/android.test.InstrumentationTestRunner

adb install -r lite/build/outputs/apk/debug/lite-debug.apk
adb install -r lite/build/outputs/apk/androidTest/debug/lite-debug-androidTest.apk
adb shell am instrument -w com.phonecam.lite.test/android.test.InstrumentationTestRunner
```

Os APKs de teste são gerados com `assembleDebug assembleDebugAndroidTest`.
No Windows, o `build.ps1` compila guardando tudo no disco `D:`.
