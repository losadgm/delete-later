# IPS2026-PL103

Aplicación de escritorio para gestionar un club deportivo: empleados y sus
horarios, vacaciones, tickets de las instalaciones, equipos de trabajo, socios,
bonos, reservas, cursos, recibos, un panel con las cifras del club y los derechos
de cada persona sobre sus datos personales.

Está hecha con Java 17, Swing (FlatLaf y MigLayout), SQLite y Maven.

## Uso

Compilar y pasar todos los tests, igual que hace la integración continua:

```bash
mvn -B verify
```

Arrancar la aplicación:

```bash
mvn -q compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt
java -cp "target/classes:$(cat target/cp.txt)" ips103.app.presentation.swing.SwingMain
```

En Windows el separador del classpath es `;` en lugar de `:`. La ventana de
inicio permite cargar un escenario de demostración, elegir el usuario y abrir las
funcionalidades que su rol puede usar.

La configuración está en `src/main/resources/application.properties`.

## Estructura

| Paquete (`ips103.app`) | Contenido                                                     |
| ---------------------- | ------------------------------------------------------------- |
| `domain`               | Entidades y reglas de negocio; no depende de ninguna capa     |
| `service`              | Un comando por caso de uso, permisos y transacciones          |
| `persistence`          | Contratos de los repositorios y su implementación con SQLite  |
| `presentation`         | Ventanas Swing: cada vista con su controlador                 |
| `CompositionRoot`      | Crea y conecta todas las piezas                               |

## Documentación

- Sitio: <https://losadgm.github.io/IPS2026-PL103/>
- Guía de arquitectura: <https://losadgm.github.io/IPS2026-PL103/architecture.html>,
  también en PDF en [`docs/architecture/`](docs/architecture/) junto con un resumen
- Javadoc: <https://losadgm.github.io/IPS2026-PL103/javadoc/>

Las fuentes del sitio están en la rama `documentation`.
