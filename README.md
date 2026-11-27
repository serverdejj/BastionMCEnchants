# BastionMCEnchants 1.0.4
Proyecto Java 21 para Purpur/Paper 1.21.11. Primera versión de pruebas.

## Compilación
Sube el contenido de esta carpeta a un repositorio GitHub (incluye `.github/workflows/build.yml`). En Actions, ejecuta Build BastionMCEnchants y descarga el artefacto. Extrae el JAR y colócalo en `plugins/`, con el servidor detenido. Alternativamente, ejecuta `mvn clean package` con Java 21 y Maven; el JAR estará en `target/`. No se incluye un JAR precompilado.

## Comandos (OP o consola; edición del objeto requiere jugador)
- `/enchants give JUGADOR saltodevuelo 1 1` (niveles 1–3)
- `/enchants give JUGADOR 3x3 4 1` (niveles 1–4)
- `/enchants pergamino give JUGADOR 1`
- `/enchants pergamino remove` (objeto en mano)
- `/enchants porcentajes 75 20 5` (libro en mano)
- `/enchants exito 75` (ajusta fallo restante, conserva destrucción)
- `/enchants fallo 20` (ajusta éxito restante, conserva destrucción)
- `/enchants destruccion 5` (ajusta éxito restante, conserva fallo)
- `/enchants reset` (100/0/0)
- `/enchants reload`, `/enchants list`
Si se sostiene una pila de libros idénticos, se actualiza la pila completa. Separar un libro antes de editarlo para cambiar solo uno.

## Pruebas recomendadas
1. Aplicar libros desde el inventario personal, colocando el libro en el cursor y haciendo clic sobre el objeto. Comprobar que no se consume con un objeto incompatible, ni con un nivel igual o inferior al que ya tiene. Los niveles superiores reemplazan al anterior. No hay combinación de libros personalizada.
2. Probar 100/0/0, 0/100/0, 0/0/100 con objetos desechables. Con pergamino, la destrucción consume el pergamino y el libro, no el equipo. Solo uno aplicado simultáneamente.
3. Salto de Vuelo: SHIFT + ESPACIO en suelo, elytra equipada, altura objetivo 10/15/20, despliegue automático al llegar; techo sólido detiene el impulso. Cooldown persistente de 300 s por UUID. Verificar altura real, cancelaciones de vuelo y restricciones en el servidor.
4. 3x3: niveles 25/50/75/100%, planos vertical y horizontal, desgaste vanilla por cada bloque efectivamente roto mediante Player.breakBlock. Irrompibilidad puede reducir desgaste. Los ocho bloques adicionales se procesan al tick siguiente, solo si desapareció el central y sigue equipado el mismo tipo de pico con mismos metadatos (ignorando daño). Se excluyen bloques no adecuados al pico, indestructibles, líquidos y bloques con TileState. No hay desactivación por SHIFT.
5. Probar Fortuna, Toque de Seda, recompensas raras de BastionMCMines y bordes de minas/protecciones con jugador no OP. Cada bloque adicional usa el evento estándar de rotura, por lo que las protecciones y recompensas que escuchan ese evento pueden intervenir. No se ha probado con las versiones reales de los plugins personalizados; si BastionMCMines cancela el evento central y lo procesa por su cuenta, hará falta un hook específico.
6. WorldGuard: Salto de Vuelo consulta regiones bloqueadas y la flag opcional glide si está registrada, mediante reflexión. Si falla la consulta, bloquea el salto. También consulta un evento de planeo antes de iniciar el impulso. BastionMCProtections: no hay API directa verificada; depende de listeners de rotura y planeo. Configura mundos/regiones bloqueados según necesidad y prueba en tu instalación antes de habilitar a jugadores. No se ha verificado comportamiento de yunques, afiladoras o smithing con otros plugins.

## Archivos
`config.yml`: textos, materiales, lore, porcentajes, altura, cooldown, sonidos, partículas y restricciones. Admite & y &#RRGGBB. `cooldowns.yml` se genera automáticamente; conservar al actualizar. Los encantamientos y pergaminos se almacenan con PersistentDataContainer. Conserva los datos existentes y lore ajeno al actualizar un encantamiento.

## Estado
Código fuente revisado estáticamente; no compilado ni probado en un servidor por falta de Maven y acceso al repositorio Paper en el entorno de creación. Validar el build y realizar las pruebas antes de producción.

### 1.0.3
Filtro vanilla MINEABLE_PICKAXE para centro y vecinos, conserva herramienta adecuada y exclusiones. Diagnóstico por coordenada y estado real, resincronización de bloques con el cliente al tick siguiente. No modifica vuelo. No compilado ni probado en servidor.

### 1.0.4
3 capas hacia el interior de la cara minada, 26 bloques adicionales como máximo. Conserva filtros, eventos y desgaste vanilla. Actualizar opcionalmente la descripción del libro en config.yml. No modifica vuelo.

## v1.0.5 — Golpe Helado y Decapitador

- `/enchants give JJFOOX golpehelado 3 1`
- `/enchants give JJFOOX decapitador 4 1`
- Espadas exclusivamente. Sin cooldown. Golpe Helado usa daño FREEZE atribuido al atacante, 1 HP por segundo, durante 4/8/12 segundos (último tick excluido). Sin ralentización ni congelación física; ActionBar y partículas configurables. El efecto termina al morir, desconectarse o cambiar de mundo. Los eventos de daño pueden ser cancelados por otros plugins.
- Decapitador: 25/50/75/100% al matar directamente a un jugador con espada. Añade una cabeza a los drops de muerte con el perfil de la víctima y el nombre del asesino. No se activa por hipotermia, proyectiles ni muertes ambientales. La skin depende del perfil disponible en el servidor.
- Las nuevas claves YAML se agregan automáticamente sin sobrescribir valores existentes. Los mensajes de ayuda/lista antiguos personalizados se conservan.
- La minería y el vuelo de v1.0.4 no se modificaron. Compilación y pruebas en servidor pendientes.

## 1.0.6
Golpe Helado: evita reactivación por daño propio, limpia ActionBar al finalizar. Lore personalizado al inicio; /enchants lore actualiza el objeto en mano (OP). Duraciones 4/8/12 s conservadas.
