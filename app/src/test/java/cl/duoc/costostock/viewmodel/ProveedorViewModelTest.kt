package cl.duoc.costostock.viewmodel

import android.graphics.Bitmap
import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.model.CategoriaProducto
import cl.duoc.costostock.network.LoteRequest
import cl.duoc.costostock.repository.LoteRepository
import cl.duoc.costostock.repository.ProductoExterno
import cl.duoc.costostock.repository.ProductoExternoRepository
import cl.duoc.costostock.repository.Resultado
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.maps.shouldNotContainKey
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class ProveedorViewModelTest : FunSpec({

    beforeSpec { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterSpec { Dispatchers.resetMain() }

    val foto = mockk<Bitmap>()

    fun crearVm(
        lotes: LoteRepository = mockk(relaxed = true),
        productos: ProductoExternoRepository = mockk(),
        conSesion: Boolean = true
    ) = ProveedorViewModel(lotes, productos, codificarFoto = { "BASE64FOTO" }, reloj = { 1_000L }).also {
        if (conSesion) it.configurarSesion(1L, "Minimarket Demo", "VALIDADO")
    }

    // Completa un formulario válido
    fun ProveedorViewModel.llenarFormulario() {
        onNombreChange("Arroz grado 1 pack x6")
        onDescripcionChange("Bolsas de 1 kg selladas")
        onCategoriaChange(CategoriaProducto.ABARROTES_ENVASADOS)
        onStockChange("12")
        onMontoChange("5000")
        onPrecioNormalChange("9000")
        onCaducidadChange("31/12/2099")
        onVigenciaChange("6")
        onFotoCapturada(foto)
    }

    val nutella = ProductoExterno(
        codigoBarras = "3017620422003", nombre = "Nutella", marca = "Ferrero", cantidad = "400 g",
        categorias = null, imagenUrl = null, nutriScore = "e", ecoScore = "d", kgCo2PorKg = 5.35
    )

    context("formulario y RF-06 (comisión 10 %)") {
        test("los campos numéricos solo aceptan dígitos y se limitan en largo") {
            val vm = crearVm()
            vm.onStockChange("12a3456789")
            vm.onMontoChange("5.000")
            vm.onPrecioNormalChange("9x000")
            vm.onCaducidadChange("31-12/2099abc")
            vm.onVigenciaChange("12345h")
            vm.onCodigoBarrasChange("301-762-042-2003-99")

            val s = vm.publicarState.value
            s.stockTexto shouldBe "123456"
            s.montoLiquidoTexto shouldBe "5000"
            s.precioNormalTexto shouldBe "9000"
            s.caducidadTexto shouldBe "3112/2099"
            s.vigenciaHorasTexto shouldBe "1234"
            s.codigoBarrasTexto shouldBe "30176204220039"
        }

        test("la comisión es el 10 % del monto líquido y se suma al precio de oferta") {
            val vm = crearVm()
            vm.calcularComision(5000) shouldBe 500
            vm.calcularComision(1995) shouldBe 200

            vm.onMontoChange("5000")
            vm.publicarState.value.comision shouldBe 500
            vm.publicarState.value.precioOfertaFinal shouldBe 5500

            vm.onMontoChange("")
            vm.publicarState.value.precioOfertaFinal shouldBe 0
        }

        test("la foto guarda la hora de captura") {
            val vm = crearVm()
            vm.onFotoCapturada(foto)
            vm.publicarState.value.fotoCapturada shouldBe foto
            vm.publicarState.value.fechaCapturaFotoMillis shouldBe 1_000L
        }
    }

    context("validarLote") {
        test("formulario vacío informa todos los campos obligatorios") {
            val errores = crearVm().validarLote(PublicarLoteUiState())
            errores.keys shouldBe setOf(
                CampoLote.NOMBRE, CampoLote.DESCRIPCION, CampoLote.CATEGORIA, CampoLote.STOCK, CampoLote.MONTO,
                CampoLote.PRECIO_NORMAL, CampoLote.CADUCIDAD, CampoLote.VIGENCIA, CampoLote.FOTO
            )
        }

        test("RF-04: rechaza alimentos frescos") {
            val errores = crearVm().validarLote(PublicarLoteUiState(nombreProducto = "Pollo entero"))
            errores[CampoLote.NOMBRE] shouldBe "No se permiten alimentos frescos"
        }

        test("valores en cero, precio normal menor a la oferta y fechas inválidas") {
            val vm = crearVm()
            val base = PublicarLoteUiState(stockTexto = "0", montoLiquidoTexto = "0", precioNormalTexto = "0",
                caducidadTexto = "32/13/2099", vigenciaHorasTexto = "0", codigoBarrasTexto = "123")
            val e = vm.validarLote(base)
            e[CampoLote.STOCK] shouldBe "El stock debe ser mayor a 0"
            e[CampoLote.MONTO] shouldBe "El monto líquido debe ser mayor a 0"
            e[CampoLote.PRECIO_NORMAL] shouldBe "El precio normal debe ser mayor a 0"
            e[CampoLote.CADUCIDAD] shouldBe "Use el formato dd/mm/aaaa"
            e[CampoLote.VIGENCIA] shouldBe "La vigencia debe ser mayor a 0 horas"
            e[CampoLote.CODIGO_BARRAS] shouldBe "El código de barras debe tener entre 8 y 14 dígitos"

            val e2 = vm.validarLote(base.copy(precioNormalTexto = "5000", precioOfertaFinal = 5500, caducidadTexto = "01/01/1960"))
            e2[CampoLote.PRECIO_NORMAL] shouldBe "Debe ser mayor al precio de oferta (5500)"
            e2[CampoLote.CADUCIDAD] shouldBe "La fecha debe ser futura"
        }

        test("un formulario completo no tiene errores") {
            val vm = crearVm()
            vm.llenarFormulario()
            vm.validarLote(vm.publicarState.value).shouldBeEmpty()
        }

        test("al corregir un campo se borra solo su error") {
            val vm = crearVm()
            vm.publicarLote()
            vm.publicarState.value.errores shouldContainKey CampoLote.NOMBRE
            vm.onNombreChange("Arroz")
            vm.publicarState.value.errores shouldNotContainKey CampoLote.NOMBRE
            vm.publicarState.value.errores shouldContainKey CampoLote.STOCK
        }
    }

    context("publicar lote (POST /api/lotes)") {
        test("envía el lote completo con la foto en Base64 y refresca el panel") {
            val lotes = mockk<LoteRepository>()
            val enviado = slot<LoteRequest>()
            coEvery { lotes.publicar(capture(enviado)) } returns Resultado.Exito(TestDatos.lote(id = 6))

            // CORRECCIÓN: Se retira Response.success() para que coincida con Resultado.Exito
            coEvery { lotes.metricas(1L) } returns Resultado.Exito(TestDatos.metricas())
            coEvery { lotes.misLotes(1L) } returns Resultado.Exito(listOf(TestDatos.lote(id = 6)))

            val vm = crearVm(lotes)
            vm.llenarFormulario()
            vm.onCodigoBarrasChange("3017620422003")

            vm.publicarLote() shouldBe true

            val s = vm.publicarState.value
            s.publicado shouldBe true
            s.enviando shouldBe false
            s.lotePublicado?.id shouldBe 6L
            with(enviado.captured) {
                idProveedor shouldBe 1L
                nombre shouldBe "Arroz grado 1 pack x6"
                categoria shouldBe "ABARROTES_ENVASADOS"
                stock shouldBe 12
                montoLiquido shouldBe 5000
                precioNormal shouldBe 9000
                fechaCaducidad shouldBe "31/12/2099"
                vigenciaHoras shouldBe 6
                codigoBarras shouldBe "3017620422003"
                fotoBase64 shouldBe "BASE64FOTO"
            }
            vm.panelState.value.lotes shouldHaveSize 1
        }

        test("sin código de barras se envía null") {
            val lotes = mockk<LoteRepository>(relaxed = true)
            val enviado = slot<LoteRequest>()
            coEvery { lotes.publicar(capture(enviado)) } returns Resultado.Exito(TestDatos.lote())
            val vm = crearVm(lotes)
            vm.llenarFormulario()
            vm.publicarLote()
            enviado.captured.codigoBarras shouldBe null
        }

        test("muestra el error del backend (p. ej. comercio no validado)") {
            val lotes = mockk<LoteRepository>()
            coEvery { lotes.publicar(any()) } returns Resultado.Error("El comercio 1 aún no está validado", 403)
            val vm = crearVm(lotes)
            vm.llenarFormulario()

            vm.publicarLote() shouldBe true

            vm.publicarState.value.errorServidor shouldBe "El comercio 1 aún no está validado"
            vm.publicarState.value.publicado shouldBe false
            vm.publicarState.value.enviando shouldBe false

            vm.onStockChange("13")   // editar el formulario borra el error del servidor
            vm.publicarState.value.errorServidor shouldBe null
        }

        test("no envía si el formulario tiene errores o no hay sesión de comercio") {
            val lotes = mockk<LoteRepository>()
            val vm = crearVm(lotes)
            vm.publicarLote() shouldBe false

            val sinSesion = crearVm(lotes, conSesion = false)
            sinSesion.llenarFormulario()
            sinSesion.publicarLote() shouldBe false
            sinSesion.publicarState.value.errorServidor shouldContain "Inicia sesión"

            coVerify(exactly = 0) { lotes.publicar(any()) }
        }

        test("ignora un segundo envío mientras el primero está en curso") {
            val lotes = mockk<LoteRepository>(relaxed = true)
            val pendiente = CompletableDeferred<Resultado<cl.duoc.costostock.network.LotePublicadoDto>>()
            coEvery { lotes.publicar(any()) } coAnswers { pendiente.await() }
            val vm = crearVm(lotes)
            vm.llenarFormulario()

            vm.publicarLote() shouldBe true
            vm.publicarState.value.enviando shouldBe true
            vm.publicarLote() shouldBe false

            pendiente.complete(Resultado.Exito(TestDatos.lote()))
            coVerify(exactly = 1) { lotes.publicar(any()) }
        }

        test("reiniciar deja el formulario en blanco") {
            val vm = crearVm()
            vm.llenarFormulario()
            vm.reiniciarFormulario()
            vm.publicarState.value shouldBe PublicarLoteUiState()
        }
    }

    context("autocompletar con la API externa Open Food Facts") {
        test("completa nombre y descripción con los datos del producto") {
            val productos = mockk<ProductoExternoRepository>()
            coEvery { productos.buscar("3017620422003") } returns Resultado.Exito(nutella)
            val vm = crearVm(productos = productos)
            vm.publicarLote()                       // deja errores en nombre y descripción
            vm.onCodigoBarrasChange("3017620422003")

            vm.autocompletarDesdeCodigo()

            val s = vm.publicarState.value
            s.buscandoProducto shouldBe false
            s.nombreProducto shouldBe "Nutella"
            s.descripcion shouldBe "Ferrero · 400 g"
            s.mensajeProducto shouldContain "5,35 kg CO₂e por kg"
            s.errores shouldNotContainKey CampoLote.NOMBRE
            s.errores shouldNotContainKey CampoLote.DESCRIPCION
        }

        test("no reemplaza una descripción ya escrita") {
            val productos = mockk<ProductoExternoRepository>()
            coEvery { productos.buscar(any()) } returns Resultado.Exito(nutella)
            val vm = crearVm(productos = productos)
            vm.onDescripcionChange("Frascos con etiqueta dañada")
            vm.onCodigoBarrasChange("3017620422003")

            vm.autocompletarDesdeCodigo()

            vm.publicarState.value.descripcion shouldBe "Frascos con etiqueta dañada"
        }

        test("código inválido o producto no encontrado") {
            val productos = mockk<ProductoExternoRepository>()
            coEvery { productos.buscar("12345678") } returns Resultado.Error("El producto 12345678 no está registrado", 404)
            val vm = crearVm(productos = productos)

            vm.onCodigoBarrasChange("123")
            vm.autocompletarDesdeCodigo()
            vm.publicarState.value.errores shouldContainKey CampoLote.CODIGO_BARRAS
            coVerify(exactly = 0) { productos.buscar("123") }

            vm.onCodigoBarrasChange("12345678")
            vm.autocompletarDesdeCodigo()
            vm.publicarState.value.mensajeProducto shouldBe "El producto 12345678 no está registrado"
            vm.publicarState.value.buscandoProducto shouldBe false
        }
    }

    context("panel del comercio") {
        test("configurarSesion usa un nombre por defecto y calcula si está verificado") {
            val vm = crearVm(conSesion = false)
            vm.panelState.value.verificado shouldBe true
            vm.configurarSesion(3L, " ", "PENDIENTE")
            vm.panelState.value.nombreComercio shouldBe "Mi comercio"
            vm.panelState.value.verificado shouldBe false
        }

        test("cargarPanel trae métricas y mis lotes") {
            val lotes = mockk<LoteRepository>()
            coEvery { lotes.metricas(1L) } returns Resultado.Exito(TestDatos.metricas())
            coEvery { lotes.misLotes(1L) } returns Resultado.Exito(listOf(TestDatos.lote(1), TestDatos.lote(2)))
            val vm = crearVm(lotes)

            vm.cargarPanel()

            val p = vm.panelState.value
            p.cargando shouldBe false
            p.error shouldBe null
            p.metricas?.ventasMesActual shouldBe 11550
            p.lotes shouldHaveSize 2

            val resumen = vm.resumenImpacto()
            resumen.totalKgCo2Evitado shouldBe 42.0
            resumen.equivalenciaArbolesPlantados shouldBe 2
            resumen.totalLotesVendidosOComprados shouldBe 1
            resumen.montoLiquidoTotalAcumulado shouldBe 10000
        }

        test("cargarPanel informa el error de red y conserva lo que ya tenía") {
            val lotes = mockk<LoteRepository>()
            coEvery { lotes.metricas(1L) } returns Resultado.Error("Sin conexión con ms-transacciones")
            coEvery { lotes.misLotes(1L) } returns Resultado.Error("Sin conexión con ms-transacciones")
            val vm = crearVm(lotes)

            vm.cargarPanel()

            vm.panelState.value.error shouldBe "Sin conexión con ms-transacciones"
            vm.panelState.value.metricas shouldBe null
            vm.resumenImpacto().totalKgCo2Evitado shouldBe 0.0

            coEvery { lotes.metricas(1L) } returns Resultado.Exito(TestDatos.metricas())
            vm.cargarPanel()
            vm.panelState.value.error shouldBe "Sin conexión con ms-transacciones"   // falló misLotes
            vm.panelState.value.metricas?.idProveedor shouldBe 1L
        }

        test("cargarPanel sin sesión no llama al backend") {
            val lotes = mockk<LoteRepository>()
            val vm = crearVm(lotes, conSesion = false)
            vm.cargarPanel()
            vm.panelState.value.error shouldBe "No hay un comercio con sesión iniciada"
            coVerify(exactly = 0) { lotes.metricas(any()) }
        }

        test("retirar lote (DELETE) lo quita de la lista") {
            val lotes = mockk<LoteRepository>()
            coEvery { lotes.metricas(1L) } returns Resultado.Exito(TestDatos.metricas())
            coEvery { lotes.misLotes(1L) } returnsMany listOf(
                Resultado.Exito(listOf(TestDatos.lote(1), TestDatos.lote(2))),
                Resultado.Exito(listOf(TestDatos.lote(2)))
            )
            coEvery { lotes.retirar(1L) } returns Resultado.Exito(Unit)
            coEvery { lotes.retirar(2L) } returns Resultado.Error("No existe el lote con id 2", 404)
            val vm = crearVm(lotes)
            vm.cargarPanel()

            vm.retirarLote(1L)
            vm.panelState.value.lotes.map { it.id } shouldBe listOf(2L)
            vm.panelState.value.mensaje shouldBe "Lote retirado del catálogo"

            vm.limpiarMensajes()
            vm.retirarLote(2L)
            vm.panelState.value.error shouldBe "No existe el lote con id 2"
            vm.limpiarMensajes()
            vm.panelState.value.error shouldBe null
        }

        test("editar lote (PUT) mantiene los datos y cambia stock y monto") {
            val lotes = mockk<LoteRepository>(relaxed = true)
            val enviado = slot<LoteRequest>()
            val original = TestDatos.lote(id = 1, descripcion = null, codigoBarras = "3017620422003")

            // 1. Simular la obtención de métricas para evitar el ClassCastException del mock relajado
            coEvery { lotes.metricas(1L) } returns Resultado.Exito(TestDatos.metricas())

            // 2. Simular edición exitosa
            coEvery { lotes.editar(1L, capture(enviado)) } returns Resultado.Exito(original.copy(stock = 3))

            // 3. Simular carga inicial exitosa
            coEvery { lotes.misLotes(1L) } returns Resultado.Exito(listOf(original))

            val vm = crearVm(lotes)
            vm.cargarPanel()

            // 4. Simular que, luego de editar, la lista se recarga trayendo el lote actualizado
            coEvery { lotes.misLotes(1L) } returns Resultado.Exito(listOf(original.copy(stock = 3)))

            vm.editarLote(original, nuevoStock = 3, nuevoMontoLiquido = 4000)

            with(enviado.captured) {
                stock shouldBe 3
                montoLiquido shouldBe 4000
                descripcion shouldBe "Arroz pack x6"
                fechaCaducidad shouldBe "31/12/2099"
                codigoBarras shouldBe "3017620422003"
                (vigenciaHoras >= 1) shouldBe true
            }

            vm.panelState.value.lotes.first().stock shouldBe 3
            vm.panelState.value.mensaje shouldBe "Lote actualizado"
        }

        test("editar lote con datos inválidos, sin sesión o rechazado por el servidor") {
            val lotes = mockk<LoteRepository>()
            coEvery { lotes.editar(any(), any()) } returns Resultado.Error("El lote 1 pertenece a otro comercio", 403)
            val vm = crearVm(lotes)

            vm.editarLote(TestDatos.lote(), 0, 4000)
            vm.panelState.value.error shouldBe "Stock y monto deben ser mayores a 0"

            vm.editarLote(TestDatos.lote(), 2, 4000)
            vm.panelState.value.error shouldBe "El lote 1 pertenece a otro comercio"

            crearVm(lotes, conSesion = false).editarLote(TestDatos.lote(), 2, 4000)
            coVerify(exactly = 1) { lotes.editar(any(), any()) }
        }

        test("conversión de fechas y vigencia para el PUT") {
            val vm = crearVm()
            val manana = LocalDate.now().plusDays(1).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            vm.fechaParaServidor("2027-03-05T23:59:00") shouldBe "05/03/2027"
            vm.fechaParaServidor(null) shouldBe manana
            vm.fechaParaServidor("no-es-fecha") shouldBe manana

            vm.horasRestantes(LocalDateTime.now().plusHours(5).plusMinutes(30).toString()) shouldBe 5
            vm.horasRestantes(LocalDateTime.now().minusHours(3).toString()) shouldBe 1
            vm.horasRestantes(null) shouldBe 1
        }
    }
})