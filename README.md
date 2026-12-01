# 🛒 CostoStock | Marketplace Móvil de Excedentes

> Conectando comercios locales con usuarios para reducir el desperdicio de alimentos a través de la tecnología, generando un impacto ambiental medible y positivo.

CostoStock es una aplicación móvil nativa para Android diseñada para la adquisición de lotes de productos a punto de expirar o en sobrestock a precios de oferta bajo su valor normal. Su objetivo principal es mitigar el desperdicio de alimentos mientras calcula y transparenta la reducción de la huella de carbono de cada usuario.

## 👥 Integrantes del Equipo

* **MARIO ANTONIO QUINTERO ALMENDRAS:** Configuración de arquitectura MVVM, `CatalogoViewModel`, integración GPS y pantallas Catálogo, Mapa y Detalle.
* **ROMINA PAZ CARRASCO RUIZ:** Diseño de `CarritoCheckoutScreen`, `CarritoCheckoutViewModel`, configuración de `AppNavigation` e integración de red.
* **NICOLAS FERNANDO JARAMILLO ZAMORA:** Configuración de Base de Datos Room, DAOs, Gestor de Notificaciones Nativas y pantallas de Vouchers e Impacto.
* **NICOL ANDREINA VALERO LOPEZ:** Creación de `ProveedorViewModel`, integración de Cámara nativa y pantallas PublicarLote y ValidarVoucher.

---

## ✨ Funcionalidades Implementadas

* **Autenticación y Roles:** Registro e inicio de sesión reales conectados a `ms-usuarios` (contraseñas cifradas con BCrypt y validación de RUT módulo 11) para compradores y comercios.
* **Catálogo y Geolocalización (GPS):** Listado en tiempo real de lotes activos, alternancia entre lista y mapa visual, y filtrado por radio de distancia (5, 15 o 30 km) mediante la fórmula de Haversine.
* **Carrito, Checkout y Notificaciones:** Reserva temporal con temporizador de 10 minutos, cálculo automático de comisión del 5%, generación de voucher digital y alertas push locales mediante `NotificationManager`.
* **Panel de Proveedor y Validación QR:** Publicación de lotes con captura fotográfica nativa en Base64, edición de stock/precios, retiro de ofertas, métricas del comercio y validación de vouchers mediante código QR.
* **Persistencia Local e Impacto Ambiental:** Almacenamiento en base de datos local Room (`SQLite`) y cálculo de kilogramos de CO₂ evitados equivalentes en árboles plantados al año.
* **Consulta de Productos Externos:** Búsqueda por código de barras conectada directamente a Open Food Facts para visualizar marca, imagen, Nutri-Score, Eco-Score y huella de carbono.

---

## 🔌 Endpoints Utilizados

### Microservicios Propios (Repositorio [`Backend-CostoStock`](https://github.com/SevenA7X/Backend-CostoStock), Spring Boot + Kotlin)

| Pantalla / Módulo | Método y Ruta | Microservicio |
| :--- | :--- | :--- |
| Login | `POST /api/auth/login` | `ms-usuarios` (`8082`) |
| Registro de usuario | `POST /api/auth/registro` | `ms-usuarios` (`8082`) |
| Registro de comercio | `POST /api/proveedores/registro` | `ms-usuarios` (`8082`) |
| Catálogo y mapa | `GET /api/catalogo?lat&lon&radioKm` | `ms-transacciones` (`8081`) |
| Publicar lote | `POST /api/lotes` | `ms-transacciones` (`8081`) |
| Panel: mis lotes | `GET /api/lotes?idProveedor={id}` | `ms-transacciones` (`8081`) |
| Panel: editar lote | `PUT /api/lotes/{id}` | `ms-transacciones` (`8081`) |
| Panel: retirar lote | `DELETE /api/lotes/{id}` | `ms-transacciones` (`8081`) |
| Panel: métricas | `GET /api/proveedores/{id}/metricas` | `ms-transacciones` (`8081`) |
| Checkout | `POST /api/vouchers/generar` | `ms-transacciones` (`8081`) |
| Validar voucher | `POST /api/vouchers/validar?codigoQr&idProveedor` | `ms-transacciones` (`8081`) |
| Mis vouchers | `GET /api/vouchers` | `ms-transacciones` (`8081`) |

### API Externa (Retrofit Independiente)

| Uso | Método y Endpoint |
| :--- | :--- |
| Ficha técnica y huella de carbono | `GET https://world.openfoodfacts.org/api/v2/product/{codigoBarras}?fields=product_name,brands,quantity,image_front_url,nutriscore_grade,environmental_score_grade,environmental_score_data` |

### Cuentas de Prueba

| Correo | Contraseña | Rol |
| :--- | :--- | :--- |
| `test@duocuc.cl` | `123456` | Comprador |
| `minimarket@costostock.cl` | `comercio123` | Comercio validado |
| `botilleria@costostock.cl` | `comercio123` | Comercio validado |

---

## 🚀 Pasos para Ejecutar el Proyecto

1. **Levantar el Backend:** Abrir el repositorio [`Backend-CostoStock`](https://github.com/SevenA7X/Backend-CostoStock) en IntelliJ IDEA y ejecutar en paralelo `ms-usuarios` (puerto `8082`) y `ms-transacciones` (puerto `8081`).
2. **Abrir en Android Studio:** Importar la carpeta raíz `costostock` y esperar a que finalice la sincronización de Gradle.
3. **Conectar Dispositivo Físico por USB:** Activar la *Depuración por USB* en el teléfono Android y ejecutar en la terminal de Android Studio los túneles de puerto:
   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8081 tcp:8081
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8082 tcp:8082
---

## Conexión al Backend en la Nube (AWS EC2)

La aplicación móvil se comunica directamente con los microservicios desplegados en **AWS EC2** mediante la IP elástica `184.196.220.78`.

### Configuración de Endpoints (`RetrofitClient.kt`)

* **Microservicio de Transacciones (`ms-transacciones`):** `http://184.196.220.78:8081/`
* **Microservicio de Usuarios (`ms-usuarios`):** `http://184.196.220.78:8082/`

### Requisitos de Red
* Contar con acceso a internet en el emulador o dispositivo físico Android (no requiere servidores locales ni túneles `adb reverse`).
* Tráfico HTTP habilitado en `AndroidManifest.xml` (`android:usesCleartextTraffic="true"`).

🔐 APK Firmado, Llave (.jks) y Planificación (Trello)
Los artefactos firmados de distribución se encuentran alojados en la carpeta entrega/ del repositorio (entrega/app-release.apk y entrega/costostock-release.jks).

Repositorio Backend: https://github.com/SevenA7X/Backend-CostoStock

Tablero Projects: https://github.com/users/SevenA7X/projects/3

Captura de APK Firmado
Captura de Llave .jks Generada

**Captura 1** 
<img width="687" height="642" alt="Captura 1" src="https://github.com/user-attachments/assets/d17fa3ce-4829-4204-8933-c8bedf3a7ba7" />

**Captura 2**
<img width="552" height="275" alt="Captura 2" src="https://github.com/user-attachments/assets/4f490ba4-b0ae-4c3d-b6a3-a2a54308f413" />






   
