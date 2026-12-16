# Mina Mod (Forge 1.20.1) - un solo mod, sin otros mods

## Como obtener el .jar (elige UNA forma)

### Forma A - GitHub (la mas facil, no instalas nada)
1. Crea un repositorio en github.com y sube TODO el contenido de esta carpeta.
2. Entra a la pestana "Actions" -> "Compilar mod" -> espera a que termine (verde).
3. Abre esa ejecucion y descarga "mina-mod-jar": dentro esta el .jar.

### Forma B - En tu PC con el MDK oficial de Forge
1. Descarga el MDK de Forge 1.20.1 (47.3.0) desde files.minecraftforge.net y descomprimelo.
2. Borra su carpeta `src` y copia en su lugar la carpeta `src` de este proyecto.
3. Reemplaza su `build.gradle` por el de este proyecto (o deja el suyo).
4. Abre una terminal en esa carpeta y ejecuta:  `gradlew build`  (Windows)  o  `./gradlew build`
5. El .jar queda en `build/libs/`.

## Instalar
- Instala Minecraft Java 1.20.1 con Forge 47.x y pon el .jar en la carpeta `mods`.
- Para jugar con amigos: todos necesitan el MISMO .jar (en servidor y en cada cliente).

## Como se juega
1. Al entrar por primera vez apareces en el lobby (plataforma en el cielo) con $1500 en billetes.
2. **Tendero**: compra armadura, pistola, municion, hacha, picos, taladro, dinamita, totem, antorchas.
3. **Ascensorista**: parate cerca y baja a la mina. Todos los que esten cerca bajan juntos.
4. En la mina: busca metales tirados y menas. Con pico sacas 1 unidad; con **taladro** (clic derecho en la mena)
   + **dinamita** (clic derecho en la mena con agujero) salen 10 unidades. La dinamita tambien limpia escombros.
5. Mete lo que juntes en la **vagoneta** (clic derecho abre; Shift + clic derecho la agarra y la llevas contigo).
6. Llevala al **mini ascensor dorado** de la sala de inicio: sube y cuando vuelve te da billetes por lo que
   sobre de la meta (+ bono del 10% de la meta al cumplirla).
7. **Capataz**: "Terminar el turno" -> si no llegaste a la meta, lo que falte queda como DEUDA y se suma a la
   meta del siguiente nivel. Cada nivel: mina mas destruida, menos menas, mas monstruos y meta mas alta.
8. Si un companero cae queda en espectador. Compra un **totem de reanimacion** y usalo (clic derecho) para
   revivirlo delante tuyo.
9. **Voz**: manten la tecla **U** para hablar (voz por proximidad, 32 bloques). Cambiala en Controles.
   Los monstruos guardan tus frases y las repiten con voz grave cuando aparecen.
10. **Estamina**: barra con rayo a la derecha. Correr la gasta; al caminar o frenar se regenera.

## Ajustes rapidos
- Precios y limites: `game/Shop.java`
- Dinero inicial y viatico: `game/MinaGame.java` (START_MONEY, VIATICO)
- Metas: `game/MinaData.java` (metodo meta())
- Comandos: `/mina lobby` (volver al lobby), `/mina instalar` (reconstruir lobby, op), `/mina dinero <n>` (op)

## Graficos ultra realistas
Un mod no puede dar graficos 4K realistas por si solo. Instala aparte (opcional): Iris Shaders + un shader
(Complementary / BSL) y un pack de texturas realista de alta resolucion.
