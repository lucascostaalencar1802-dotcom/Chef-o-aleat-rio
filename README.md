# ChefaoAleatorio

Plugin para **Minecraft Java** em servidores Paper/Spigot 1.20.4 ou compatíveis, usando Java 17.

## Recursos
- Chefão aparece cinco blocos à frente do jogador (em um espaço livre).
- Nível aleatório de 1 a 9.
- Vida: nível 1 = 20 HP; cada nível acrescenta 20 HP; nível 9 = 180 HP.
- Barra de chefe nativa do Minecraft, atualizada enquanto o chefão está vivo.
- Tipos aleatórios: zumbi, esqueleto, aranha, aranha das cavernas, saqueador, bruxa, husk, stray e vindicator.
- Habilidades: aura sombria, relâmpago tóxico visual, fúria, invocação de servos e regeneração.
- Recompensa ao derrotar: diamantes e experiência.
- Surgimento automático em jogador online aleatório.

## Comandos
- `/chefao start` — inicia os surgimentos automáticos.
- `/chefao stop` — interrompe os surgimentos automáticos.
- `/chefao spawn` — cria um chefão à sua frente (somente jogador).
- `/chefao reload` — recarrega a configuração.

Permissão: `chefao.admin` (padrão: operadores).

## Compilar
1. Instale JDK 17 e Maven.
2. Abra um terminal na pasta do projeto.
3. Execute:

```bash
mvn clean package
```

O arquivo compilado será criado em `target/ChefaoAleatorio-1.0.0.jar`.

## Instalar
Coloque o `.jar` dentro da pasta `plugins` do servidor Paper/Spigot e reinicie o servidor.

## Configuração
Edite `plugins/ChefaoAleatorio/config.yml`:
- `intervalo-segundos`: intervalo do surgimento automático (mínimo de 30 segundos).
- `spawn-automatico-ao-iniciar`: se `true`, ativa automaticamente ao ligar o servidor.

Observação: a API usada é Paper 1.20.4. Em versões diferentes, pode ser necessário atualizar a dependência no `pom.xml`.
