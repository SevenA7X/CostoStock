package cl.duoc.costostock.viewmodel

import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.data.room.VoucherDao
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ImpactoTest : FunSpec({

    beforeSpec { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterSpec { Dispatchers.resetMain() }

    test("sin vouchers el impacto parte en Semilla") {
        val estado = calcularImpacto(emptyList())
        estado.totalKgCo2Evitado shouldBe 0.0
        estado.nivel shouldBe NivelImpacto.SEMILLA
        estado.kgParaSiguienteArbol shouldBe FactoresImpacto.KG_CO2_POR_ARBOL
    }

    test("suma CO2, pagos y comercios ignorando los vouchers cancelados") {
        val estado = calcularImpacto(
            listOf(
                TestDatos.voucherEntity(1, "ENTREGADO", kg = 20.0, monto = 1000.0, idProveedor = 1),
                TestDatos.voucherEntity(2, "PENDIENTE", kg = 5.0, monto = 500.0, idProveedor = 2),
                TestDatos.voucherEntity(3, "expirado_cancelado", kg = 100.0, monto = 9999.0, idProveedor = 3)
            )
        )
        estado.totalKgCo2Evitado shouldBe 25.0
        estado.lotesSalvados shouldBe 2
        estado.comerciosApoyados shouldBe 2
        estado.totalPagado shouldBe 1500.0
        estado.kmAutoEquivalentes shouldBe 100.0
        estado.arbolesEquivalentes shouldBe (25.0 / 21.0 plusOrMinus 0.0001)
        estado.nivel shouldBe NivelImpacto.ARBOL
        estado.kgParaSiguienteArbol shouldBe (17.0 plusOrMinus 0.0001)
    }

    test("niveles de impacto por kilos") {
        NivelImpacto.paraKg(4.9) shouldBe NivelImpacto.SEMILLA
        NivelImpacto.paraKg(5.0) shouldBe NivelImpacto.BROTE
        NivelImpacto.paraKg(105.0) shouldBe NivelImpacto.BOSQUE
        NivelImpacto.paraKg(-1.0) shouldBe NivelImpacto.SEMILLA
    }

    test("ImpactoViewModel recalcula desde Room") {
        runTest {
            val dao = mockk<VoucherDao> {
                every { obtenerTodosLosVouchers() } returns flowOf(listOf(TestDatos.voucherEntity(1, kg = 6.0)))
            }
            val vm = ImpactoViewModel(dao)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect {} }
            vm.estado.value.nivel shouldBe NivelImpacto.BROTE
        }
    }
})
