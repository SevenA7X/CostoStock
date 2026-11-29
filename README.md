# 🛒 CostoStock | Marketplace Móvil de Excedentes

> Conectando comercios locales con usuarios para reducir el desperdicio de alimentos a través de la tecnología, generando un impacto ambiental medible y positivo.

CostoStock es una aplicación móvil nativa para Android diseñada para la adquisición de lotes de productos a punto de expirar o en sobrestock a precios de oferta bajo su valor normal. Su objetivo principal es mitigar el desperdicio de alimentos mientras calcula y transparenta la reducción de la huella de carbono de cada usuario.

## 🛠 Tecnologías y Arquitectura
Proyecto desarrollado 100% en **Kotlin**, adoptando las directrices modernas de Google para el ecosistema Android:
* **Lenguaje:** Kotlin
* **UI Declarativa:** Jetpack Compose (Material Design 3)
* **Arquitectura:** MVVM (Model-View-ViewModel) con dependencias inyectadas vía `ViewModelFactory`
* **Persistencia Local:** Room Database (SQLite)
* **Asincronía:** Coroutines y `StateFlow`
* **Navegación:** Jetpack Navigation Compose
* **Hardware y SO:** Google Play Services (Location API), Android `NotificationManager` y Camera API

---

## 👥 Nombres de los/las estudiantes

* **MARIO ANTONIO QUINTERO ALMENDRAS:** 
  * **[BASE]** Configuración de arquitectura MVVM, dependencias Gradle y Contrato de Datos.
  * **[Módulo 1]** Creación de CatalogoViewModel, integración de recurso nativo GPS y diseño de pantallas Catálogo, Mapa y Detalle.

* **ROMINA PAZ CARRASCO RUIZ:** 
  * **[Módulo 2]** Diseño de CarritoCheckoutScreen, creación de CarritoCheckoutViewModel y configuración de AppNavigation.

* **NICOLAS FERNANDO JARAMILLO ZAMORA:** 
  * **[Módulo 3]** Configuración de Base de Datos Room, DAOs, Gestor de Notificaciones Nativas y pantallas de Vouchers e Impacto.

* **NICOL ANDREINA VALERO LOPEZ:** 
  * **[Módulo 4]** Creación de ProveedorViewModel, integración de recurso nativo Cámara y diseño de pantallas PublicarLote y ValidarVoucher.

---

## ✨ Funcionalidades implementadas

### 1. Arquitectura y Navegación
* **Implementación MVVM:** Estructuración de la arquitectura utilizando **Jetpack Compose** y flujos reactivos mediante `StateFlow` y `ViewModel`.
* **Navegación Centralizada:** Gestión de rutas mediante `NavHost` y una barra inferior, soportando transiciones animadas y paso de parámetros seguros entre pantallas.

### 2. Catálogo y Filtrado en Tiempo Real
* **Catálogo Dinámico:** Despliegue de ofertas con opciones para alternar dinámicamente entre vista de lista y simulación de mapa visual.
* **Filtrado Espacial (GPS):** Filtrado de productos basado en el radio de distancia (5, 15 o 30 km), empleando la fórmula matemática de **Haversine** para cálculos de proximidad exactos.
* **Motor de Actualización:** Proceso en segundo plano que oculta automáticamente los productos sin stock y actualiza los estados al finalizar o caducar la oferta.

### 3. Geolocalización y Hardware
* **Integración GPS:** Uso de Google Play Services (`FusedLocationProviderClient`) para la captura precisa de las coordenadas del dispositivo.
* **Gestión de Permisos:** Administración en tiempo de ejecución para el acceso a la ubicación y a la cámara nativa para la captura fotográfica de los lotes.

### 4. Proceso de Reserva (Checkout) y Notificaciones
* **Sistema de Reserva:** Bloqueo de compra temporal mediante un temporizador de 10 minutos mientras se completa la validación del formulario de contacto.
* **Gestión Comercial:** Cálculo automático de una comisión por servicio del 5% y generación de un voucher digital de retiro tras simular el pago.
* **Alertas Nativas:** Emisión de notificaciones Push locales mediante `NotificationManager` para alertar al usuario sobre la transacción exitosa.

### 5. Módulo de Proveedores y Códigos QR
* **Publicación de Lotes:** Formulario con validaciones de campos y reglas de negocio estrictas que restringen la venta de alimentos frescos (ej. carne, fruta, verdura).
* **Transparencia de Precios:** Cálculo automático de una comisión comercial del 10% para estructurar y transparentar el precio final de la oferta al proveedor.
* **Validación de Autenticidad:** Pantalla de validación de códigos QR que verifica el voucher, previniendo la entrega de cupones expirados, ya entregados o pertenecientes a otros comercios.

### 6. Impacto Ambiental y Persistencia Local
* **Persistencia de Datos:** Implementación de base de datos local con motor **Room** (`SQLite`) para asegurar la persistencia de las métricas y el historial de vouchers.
* **Métricas Ecológicas:** Cálculo y visualización de impacto ambiental, transformando el total de kilogramos de CO2 evitados en su equivalencia de árboles plantados al año.

---

### 7. Integración con los microservicios propios (Evaluación 3)
* **Login y registro reales:** `LoginScreen`, `RegistroScreen` y `RegistroProveedorScreen` llaman a **ms-usuarios** (contraseña cifrada con BCrypt, RUT validado con módulo 11). El rol que devuelve el servidor decide si se entra al catálogo o al Panel de Comercio.
* **CRUD de lotes desde la interfaz:** publicar (`POST`), listar mis lotes (`GET`), editar stock y monto (`PUT`) y retirar (`DELETE`) contra **ms-transacciones**, con la foto de la cámara enviada en Base64.
* **Panel de Comercio con datos del servidor:** ventas del mes, CO₂ evitado y vouchers pendientes/entregados.
* **Validación de vouchers en el servidor:** el QR escaneado (o escrito a mano) se valida con `POST /api/vouchers/validar`.
* **Compra:** el checkout genera el voucher en ms-transacciones y precarga los datos del usuario con sesión.

### 8. API externa: Open Food Facts
* Se consume **directamente desde la app** con una instancia de Retrofit **separada** (`network/externa/OpenFoodFactsApiService.kt`), sin pasar por los microservicios.
* Pantalla **Consultar producto** (`ProductoExternoScreen`): con un código de barras muestra nombre, marca, imagen, Nutri-Score, Eco-Score y **huella de carbono (kg CO₂e/kg)**. Se abre desde el botón 🔍 del catálogo y desde el Panel de Comercio.
* En **Publicar Lote**, el botón 🔍 junto al código de barras autocompleta nombre y descripción.

---

## 🏗 Arquitectura de la app

```
UI (Jetpack Compose)  ──►  ViewModel (StateFlow)  ──►  Repository (Resultado<T>)  ──►  Retrofit
                                                                                     ├─ ms-usuarios      :8082
                                                                                     ├─ ms-transacciones :8081
                                                                                     └─ Open Food Facts  (API externa, instancia propia)
```

| Capa | Archivos |
|------|----------|
| `network/` | `RetrofitClient`, `UsuariosApiService`, `LotesApiService`, `TransaccionesApiService`, `externa/OpenFoodFactsApiService` |
| `data/network/` | `VoucherApiService` (vouchers) |
| `repository/` | `AuthRepository`, `LoteRepository`, `ProductoExternoRepository`, `Resultado` (manejo de errores HTTP y de red) |
| `viewmodel/` | `AuthViewModel`, `ProveedorViewModel`, `ProductoExternoViewModel`, `CatalogoViewModel`, `CarritoCheckoutViewModel`, `VouchersViewModel`, `ImpactoViewModel` |

---

## 🔌 Endpoints utilizados

### Microservicios propios (repositorio `Backend-CostoStock`, Spring Boot + Kotlin)

| Pantalla | Método y ruta | Microservicio |
|----------|---------------|---------------|
| Login | `POST /api/auth/login` | ms-usuarios (8082) |
| Registro | `POST /api/auth/registro` | ms-usuarios (8082) |
| Registro de comercio | `POST /api/proveedores/registro` | ms-usuarios (8082) |
| Catálogo y mapa | `GET /api/catalogo?lat&lon&radioKm` | ms-transacciones (8081) |
| Publicar lote | `POST /api/lotes` | ms-transacciones (8081) |
| Panel: mis lotes | `GET /api/lotes?idProveedor={id}` | ms-transacciones (8081) |
| Panel: editar lote | `PUT /api/lotes/{id}` | ms-transacciones (8081) |
| Panel: retirar lote | `DELETE /api/lotes/{id}` | ms-transacciones (8081) |
| Panel: métricas | `GET /api/proveedores/{id}/metricas` | ms-transacciones (8081) |
| Checkout | `POST /api/vouchers/generar` | ms-transacciones (8081) |
| Validar voucher | `POST /api/vouchers/validar?codigoQr&idProveedor` | ms-transacciones (8081) |
| Mis vouchers | `GET /api/vouchers` | ms-transacciones (8081) |

### API externa

| Uso | Endpoint |
|-----|----------|
| Datos y huella de carbono de un producto | `GET https://world.openfoodfacts.org/api/v2/product/{codigoBarras}?fields=product_name,brands,quantity,image_front_url,nutriscore_grade,environmental_score_grade,environmental_score_data` |

### Cuentas de prueba (las crea ms-usuarios al iniciar)

| Correo | Contraseña | Rol |
|--------|-----------|-----|
| `test@duocuc.cl` | `123456` | Comprador |
| `minimarket@costostock.cl` | `comercio123` | Comercio validado |
| `botilleria@costostock.cl` | `comercio123` | Comercio validado |

---

## 🚀 Pasos para ejecutar

1. **Levantar el backend** (repositorio `Backend-CostoStock`) en IntelliJ: ejecutar `1 - ms-usuarios (8082)` y `2 - ms-transacciones (8081)`.
2. Abrir esta carpeta en **Android Studio** y sincronizar Gradle.
3. Iniciar un emulador (API 26+) y, en la terminal del PC, redirigir los puertos al emulador:
   ```bash
   adb reverse tcp:8081 tcp:8081
   adb reverse tcp:8082 tcp:8082
   ```
   > Alternativa: en `network/RetrofitClient.kt` y `data/room/network/RetrofitClient.kt` cambiar `localhost` por `10.0.2.2`.
4. Ejecutar la app (`Shift + F10`). Ingresar con una de las cuentas de prueba.
5. Para probar la API externa: botón 🔍 del catálogo → "Prueba con: Nutella".

> ⚠️ **Nota de Permisos:** en Android 13 (API 33) o superior el sistema pedirá autorización para **enviar notificaciones** durante la primera compra. Debe aceptarse para ver el flujo completo.

---

## 🧪 Pruebas unitarias y cobertura

Pruebas con **Kotest + MockK + kotlinx-coroutines-test** en `app/src/test/` (ViewModel y Repository, con los servicios Retrofit simulados).

```bash
./gradlew testDebugUnitTest        # ejecuta las pruebas
./gradlew coberturaPruebas         # reporte: app/build/reports/cobertura/html/index.html
./gradlew verificarCobertura       # falla si la cobertura de líneas es menor a 80 %
```

En Windows: `gradlew.bat coberturaPruebas`. El reporte mide los paquetes `viewmodel`, `repository`, `network` y `data/network` (las pantallas Compose quedan fuera porque se prueban con pruebas instrumentadas).

---

## 🔐 APK firmado y llave (.jks)

1. Generar la llave (una sola vez):
   ```bash
   keytool -genkeypair -v -keystore costostock-release.jks -alias costostock -keyalg RSA -keysize 2048 -validity 10000
   ```
   También se puede hacer en Android Studio: **Build → Generate Signed App Bundle / APK → APK → Create new...**
2. Copiar `keystore.properties.example` como `keystore.properties` (en la raíz) y escribir las claves.
3. Generar el APK firmado:
   ```bash
   ./gradlew assembleRelease
   ```
   Queda en `app/build/outputs/apk/release/app-release.apk`. La configuración está en `app/build.gradle.kts` (`signingConfigs { release }`).
4. Verificar la firma: `apksigner verify --print-certs app-release.apk`.

5. Copiar a la carpeta `entrega/` del repositorio el APK (`costostock-release.apk`) y la llave (`costostock-release.jks`).

> `keystore.properties` (las contraseñas) **no** se sube. La llave y el APK sí, dentro de `entrega/`.

**Evidencias:**

![APK firmado](docs/capturas/apk-firmado.png)
![Llave generada](docs/capturas/jks.png)

---

## 📋 Evidencia de trabajo en equipo

* **Trello:** _(pegar enlace del tablero)_

![Trello](docs/capturas/trello.png)
* **GitHub:** cada integrante trabaja en su rama y hace commits de su módulo; se integra con Pull Requests.
