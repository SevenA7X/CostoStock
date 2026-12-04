# 🛒 CostoStock | Marketplace Móvil de Excedentes

> Conectando comercios locales con usuarios para reducir el desperdicio de alimentos a través de la tecnología, generando un impacto ambiental medible y positivo.

---

## 📋 Explicación del Caso Planteado

En el comercio minorista local (minimarkets, panaderías, almacenes y supermercados), grandes volúmenes de alimentos y productos en buen estado son descartados diariamente por proximidad a su fecha de vencimiento o por sobrestock operativo. Esto genera pérdidas económicas para los locatarios y un alto impacto ambiental por emisiones de gases de efecto invernadero asociadas al desperdicio alimentario.

**CostoStock** resuelve esta problemática mediante una aplicación móvil nativa para **Android** (desarrollada en **Kotlin** y **Jetpack Compose**) conectada a una arquitectura distribuida de **microservicios Spring Boot en AWS EC2**. La plataforma permite a los comercios publicar lotes de excedentes con descuentos significativos y a los consumidores localizarlos mediante GPS, reservarlos en línea, canjearlos en tienda mediante un voucher con código QR único (`CS-XXXXXXXX`) y visualizar en tiempo real los kilogramos de $\text{CO}_2$ evitados.

---

## 👥 Integrantes del Equipo

- **MARIO ANTONIO QUINTERO ALMENDRAS:** Configuración de arquitectura MVVM, `CatalogoViewModel`, integración GPS y pantallas Catálogo, Mapa y Detalle.
- **ROMINA PAZ CARRASCO RUIZ:** Diseño de `CarritoCheckoutScreen`, `CarritoCheckoutViewModel`, configuración de `AppNavigation` e integración de red.
- **NICOLAS FERNANDO JARAMILLO ZAMORA:** Configuración de Base de Datos Room, DAOs, Gestor de Notificaciones Nativas y pantallas de Vouchers e Impacto.
- **NICOL ANDREINA VALERO LOPEZ:** Creación de `ProveedorViewModel`, integración de Cámara nativa y pantallas PublicarLote y ValidarVoucher.

---

## ✨ Funcionalidades Principales de la Solución

- **Autenticación y Roles:** Registro e inicio de sesión reales conectados a `ms-usuarios` (contraseñas cifradas con BCrypt y validación de RUT chileno módulo 11) para compradores y comercios.
- **Catálogo y Geolocalización (GPS):** Listado en tiempo real de 15 lotes activos distribuidos en 5 comercios locales, alternancia entre lista y mapa visual, y filtrado por radio de distancia (5, 15 o 30 km) mediante la fórmula de Haversine.
- **Carrito, Checkout y Notificaciones:** Reserva temporal con temporizador de 10 minutos, cálculo automático de comisión del 5%, generación de voucher digital único (`CS-XXXXXXXX`) y alertas push locales mediante `NotificationManager`.
- **Panel de Proveedor, Validación QR y Control `+18`:** Publicación de lotes con captura fotográfica nativa, edición de stock/precios, retiro de ofertas, métricas del comercio y validación de vouchers mediante código QR (`CS-XXXXXXXX`), verificando la propiedad del lote (`idProveedor`) y alerta de mayoría de edad para bebidas alcohólicas.
- **Persistencia Local, Aislamiento de Sesión e Impacto Ambiental:** Almacenamiento en base de datos local Room (`SQLite`) sincronizado con el servidor, filtrando estrictamente el historial de vouchers y el cálculo de kilogramos de $\text{CO}_2$ evitados (equivalentes en árboles plantados al año) por cada usuario autenticado.
- **Consulta de Productos Externos:** Búsqueda por código de barras conectada directamente a Open Food Facts para visualizar marca, imagen, Nutri-Score, Eco-Score y huella de carbono.

---

## 📐 Diagrama de Arquitectura del Sistema

```mermaid
flowchart LR
    subgraph Android["📱 App Móvil Android (Kotlin + Jetpack Compose)"]
        UI["Pantallas UI (Material 3)"]
        VM["ViewModels (MVVM + StateFlow)"]
        ROOM["Base de Datos Local (Room / SQLite)"]
        HW["Hardware (Cámara QR + GPS)"]
        UI <--> VM
        VM <--> ROOM
        VM <--> HW
    end

    subgraph AWS["☁️ AWS EC2 (184.196.220.78)"]
        MSU["ms-usuarios (:8082)\nAuth, Roles y RUT"]
        MST["ms-transacciones (:8081)\nCatálogo, Lotes y Vouchers QR"]
        MSN["ms-notificaciones (:8083)\nAlertas de Estado"]
    end

    OFF["🌍 API Externa\nOpen Food Facts"]

    VM -- "Retrofit / REST JSON" --> MSU
    VM -- "Retrofit / REST JSON" --> MST
    VM -- "Retrofit / REST JSON" --> MSN
    VM -- "Consulta Código de Barras" --> OFF
```

---

## 🧭 Flujos de Navegación

```mermaid
flowchart TD
    LOGIN["🔐 LoginScreen\n(Inicio de Sesión / Selección de Rol)"]
    REG_U["📝 RegistroUsuarioScreen\n(Alta Comprador)"]
    REG_P["🏪 RegistroProveedorScreen\n(Alta Comercio + RUT)"]

    LOGIN --> REG_U
    LOGIN --> REG_P

    %% Flujo Comprador
    LOGIN -- "Rol: COMPRADOR" --> CAT["🛒 CatalogoScreen\n(Lista + Mapa GPS + Filtro km)"]
    CAT --> DET["📦 DetalleLoteScreen\n(Ficha + Huella CO₂ / Open Food Facts)"]
    DET --> CAR["💳 CarritoCheckoutScreen\n(Reserva 10 min + Comisión 5%)"]
    CAR --> VOU["🎟️ VouchersImpactoScreen\n(Código QR CS-XXXXXXXX + CO₂ Evitado)"]

    %% Flujo Proveedor
    LOGIN -- "Rol: PROVEEDOR" --> PROV["📊 PanelProveedorScreen\n(Mis Lotes + Métricas de Rescate)"]
    PROV --> PUB["📸 PublicarLoteScreen\n(Cámara Nativa + Precio Oferta)"]
    PROV --> VAL["📷 ValidarVoucherScreen\n(Escaneo QR + Control +18 + Canje)"]
```

### Descripción del Recorrido por Perfil
1. **Perfil Comprador:** `LoginScreen` ➔ `CatalogoScreen` (exploración en lista o mapa filtrado por distancia GPS) ➔ `DetalleLoteScreen` (visualización de descuento y análisis nutricional/ecológico) ➔ `CarritoCheckoutScreen` (reserva temporal y confirmación de pago) ➔ `VouchersImpactoScreen` (despliegue de código QR `CS-XXXXXXXX` e impacto acumulado en $\text{CO}_2$).
2. **Perfil Comercio (Proveedor):** `LoginScreen` ➔ `PanelProveedorScreen` (administración de lotes activos, edición de stock/precio y métricas del local) ➔ `PublicarLoteScreen` (captura con cámara nativa y publicación de lote) / `ValidarVoucherScreen` (lectura o ingreso de código `CS-XXXXXXXX`, verificación de comercio dueño y alerta `+18`).

---

## 📱 Capturas de Pantalla de la Aplicación

Login Usuario 
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/8a312131-f97a-4e66-9b73-811a25b09f68" />

Catalogo Usuario 
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/9ca6f888-db86-416c-b109-ff1231ad6637" />

Mapa Usuario
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/135bb007-1403-4910-8919-1b056f0ae3cc" />

Reserva de Producto 
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/cf303ca1-fa81-4e89-92fb-c2c9e2cb0717" />
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/5555a567-5787-4922-a3c3-478a9754d1b1" />
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/083c47b1-833d-492f-bd97-56236ff70b98" />

Voucher Usuario 
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/af56c344-4747-4b95-866b-5a54011ed6d8" />

Impacto ambiental Usuario 
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/824c1b5a-a8c3-47fc-832f-81d3014da410" />

Panel Vista Comercio 
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/aa038c3c-59c2-4deb-9e2a-3e91e23d72ee" />

Validación de Voucher de Usuario en el comercio asociado 
<img width="738" height="1600" alt="image" src="https://github.com/user-attachments/assets/41040b35-47e2-4d62-a468-ec85bc791e04" />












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

---

## 🧪 Cuentas de Prueba Precargadas

### 1. Cuenta Comprador (Cliente)
| Correo | Contraseña | Rol | Detalle |
| :--- | :--- | :--- | :--- |
| `test@duocuc.cl` | `123456` | Comprador | Cuenta de prueba con vouchers precargados (también permite registrar nuevos usuarios con historial en cero) |

### 2. Cuentas de Comercio (Proveedores Validados — Clave universal: `comercio123`)
| `idProveedor` | Comercio | Correo | Contraseña | Lotes Asignados en Catálogo |
| :---: | :--- | :--- | :--- | :--- |
| **1** | Minimarket Demo | `minimarket@costostock.cl` | `comercio123` | **#1** Arroz grado 1, **#2** Arvejas congeladas, **#3** Galletas integrales |
| **2** | Botillería El Puerto | `botilleria@costostock.cl` | `comercio123` | **#4** Vino tinto reserva (`+18`), **#5** Cerveza artesanal (`+18`), **#6** Snack papas fritas |
| **3** | Supermercado La Costa | `ferreteria@costostock.cl` | `comercio123` | **#7** Fideos espirales, **#8** Aceite maravilla, **#9** Atún en agua |
| **4** | Almacén Los Pinos | `almacen@costostock.cl` | `comercio123` | **#10** Salsa de tomate, **#11** Harina sin polvos, **#12** Café instantáneo |
| **5** | Panadería El Sol | `panaderia@costostock.cl` | `comercio123` | **#13** Mermelada de durazno, **#14** Té negro, **#15** Bebida Cola 3 Litros |

---

## 🌐 Conexión al Backend en la Nube (AWS EC2)

La aplicación móvil se comunica directamente con los microservicios desplegados en **AWS EC2** mediante la IP elástica `184.196.220.78`.

### Configuración de Endpoints (`RetrofitClient.kt`)
- **Microservicio de Transacciones (`ms-transacciones`):** `http://184.196.220.78:8081/`
- **Microservicio de Usuarios (`ms-usuarios`):** `http://184.196.220.78:8082/`

### Requisitos de Ejecución
- Abrir la carpeta raíz `costostock` en **Android Studio** (JDK 17+) y sincronizar Gradle, o instalar directamente el paquete `entrega/app-release.apk` en un dispositivo Android (API 26+).
- Contar con acceso a internet en el emulador o dispositivo físico Android (no requiere servidores locales ni túneles `adb reverse`).
- Tráfico HTTP habilitado en `AndroidManifest.xml` (`android:usesCleartextTraffic="true"`).

---

## 🔐 APK Firmado, Llave (.jks) y Planificación

Los artefactos firmados de distribución se encuentran alojados en la carpeta `entrega/` del repositorio (`entrega/app-release.apk`, `entrega/Clave JKS` y `entrega/LEEME.txt`).

- **Repositorio Backend:** https://github.com/SevenA7X/Backend-CostoStock
- **Tablero Projects:** https://github.com/users/SevenA7X/projects/3

### Evidencia de Compilación y Firma

**Captura 1 — APK Firmado**  
<img width="687" height="642" alt="Captura 1" src="https://github.com/user-attachments/assets/d17fa3ce-4829-4204-8933-c8bedf3a7ba7" />

**Captura 2 — Llave `.jks` Generada**  
<img width="552" height="275" alt="Captura 2" src="https://github.com/user-attachments/assets/4f490ba4-b0ae-4c3d-b6a3-a2a54308f413" />
