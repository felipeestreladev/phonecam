# PhoneCam: identidade visual

Branco com azul. Claro, leve, moderno, com cara de produto de verdade. O app Android e a página web
precisam parecer a mesma coisa.

**Ideia da marca:** um olho-lente que vigia e transmite. Calmo e confiável, não "segurança militar".

## Cores

| Nome      | Hex       | Uso                                             |
|-----------|-----------|-------------------------------------------------|
| blue-700  | `#1D4ED8` | início do gradiente, estado pressionado         |
| blue-600  | `#2563EB` | cor principal, botões, destaques                |
| blue-500  | `#3B82F6` | meio do gradiente                               |
| sky-400   | `#38BDF8` | fim do gradiente, brilhos                       |
| blue-100  | `#DBEAFE` | chips, fundos de ícone, trilhas                 |
| mist      | `#F4F8FF` | fundo das telas                                 |
| white     | `#FFFFFF` | cartões, barras                                 |
| ink       | `#0B1B3F` | texto principal, (a moldura do vídeo é branca, no app e na web)               |
| slate     | `#5B6B8C` | texto secundário                                |
| live      | `#10B981` | "no ar" / "ao vivo" (só status)                 |
| danger    | `#EF4444` | erro e ação de desligar                         |

Gradiente da marca: 135°, `#1D4ED8` → `#3B82F6` → `#38BDF8`.
Tema claro apenas. Contraste de texto no mínimo 4.5:1.

## Forma

- Raios: cartões 24, botões 16 (pílula nos chips), vídeo 24.
- Sombra suave e azulada (`rgba(37,99,235,.12)`), sem borda preta.
- Muito respiro: margem de tela 20, entre blocos 16.
- Tipografia do sistema; títulos grandes e pesados (28 a 34, 700/800), código em algarismos tabulares.

## Movimento

- Rápido 150 ms (toque), médio 250 ms (troca de estado), lento 400 ms (entrada de tela).
- Toque: escala 0,96 com mola.
- Entrada de tela: blocos sobem 16 px e aparecem, em cascata de ~60 ms.
- "No ar" / procurando / conectando: anéis de radar saindo da lente.
- Troca de câmera: o indicador desliza entre as opções.
- O movimento explica estado; nada pisca sem motivo. Na página web as animações rodam mesmo com "reduzir movimento" ligado no sistema
  (decisão do dono do projeto).

## Ícone (viewport 108 x 108, área segura central)

Fundo: gradiente da marca (135°).

Primeiro plano, tudo branco salvo o reflexo:

- Arco de transmissão: `M32.8,37.8 A30,30 0 0 1 75.2,37.8`, traço 6, pontas redondas.
- Anel da lente: centro (54, 59), raio externo 22, interno 14 (preenchimento even-odd).
- Pupila: centro (54, 59), raio 8.
- Reflexo: centro (57, 56), raio 2.6, em `#2563EB`.

Versão monocromática (ícone temático e notificação): mesma geometria sem o reflexo colorido
(o reflexo vira um furo na pupila).

## Texto

Português do Brasil, curto e direto. Botões começam com verbo.
