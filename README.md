# MortePosition

Plugin Paper/Spigot em Java (package `re.bia.morteposition`).

## O que ele faz

- Quando um jogador morre, **só ele** recebe no chat:
  - mundo/dimensão (Overworld, Nether ou The End)
  - coordenada da morte (X, Y, Z)
  - data e hora (`America/Sao_Paulo`)
- Ao renascer, a coordenada é repetida uma vez, porque na tela de
  morte o chat fica escondido.
- Toda morte é acrescentada ao log **`plugins/MortePosition/mortes.log`**,
  uma linha por morte, por exemplo:

  ```
  [2026-12-26 13:16:05] BiancaRerre morreu | mundo: world (Overworld) | coordenada: X 120 Y 64 Z -340 | causa: queda (FALL) | mensagem: BiancaRerre caiu de um lugar alto
  ```

- Comando **`/morte`** mostra de novo a sua última morte desta sessão.

## Instalar

Coloque `MortePosition.jar` na pasta `plugins/` do servidor Paper,
Spigot ou Purpur e reinicie o servidor.

## Compilar

```bash
./build.sh
```

Isso gera/instala `../plugins/MortePosition.jar` (e uma cópia
`./MortePosition.jar` nesta pasta).
