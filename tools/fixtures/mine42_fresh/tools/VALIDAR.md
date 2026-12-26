# Repetição
Usar Java 21, JARs gerados pelo ModDev + classes da main de referência. Compile todos os oito arquivos fonte + smoke real, separados do produto:
```
javac -encoding UTF-8 -proc:none -cp "$NEOFORGE_CP" -d build/classes $(find src/main/java -name '*.java') tools/Mine42ContractSmoke.java
java -Xmx1g -cp "build/classes:$MINECRAFT_RENAMED_JAR:$MINECRAFT_RESOURCES_JAR:$NEOFORGE_CP" br.com.mineflux.mine.fresh42.Mine42ContractSmoke
```
NEOFORGE_CP é classpath real de build Java + classes MineFlux da revisão indicada. Para executar o teste de blocos offline, os JARs vanilla nomeados/recursos oficiais devem preceder os JARs NeoForge (FeatureFlags precisa do loader quando o NeoForge é usado para iniciar um servidor). Isso NÃO é launch NeoForge. Não executar nem modificar saves de usuário. O adapter não tem route real e não registra eventos.
