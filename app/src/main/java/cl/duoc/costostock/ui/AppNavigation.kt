package cl.duoc.costostock.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cl.duoc.costostock.data.room.CostoStockDatabase
import cl.duoc.costostock.model.LoteOferta
import cl.duoc.costostock.viewmodel.AuthViewModel
import cl.duoc.costostock.viewmodel.CarritoCheckoutViewModel
import cl.duoc.costostock.viewmodel.CatalogoViewModel
import cl.duoc.costostock.viewmodel.ImpactoViewModel
import cl.duoc.costostock.viewmodel.ModulosViewModelFactory
import cl.duoc.costostock.viewmodel.ProductoExternoViewModel
import cl.duoc.costostock.viewmodel.ProveedorViewModel
import cl.duoc.costostock.viewmodel.VouchersViewModel

sealed class Screen(val route: String, val title: String, val icon: String) {
    object Ofertas : Screen("ofertas", "Ofertas", "🛒")
    object Mapa : Screen("mapa", "Mapa", "📍")
    object Vouchers : Screen("vouchers", "Vouchers", "🎟️")
    object Impacto : Screen("impacto", "Impacto", "🌱")
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val context = LocalContext.current

    val database = remember { CostoStockDatabase.getDatabase(context) }
    val viewModelFactory = remember { ModulosViewModelFactory(database.voucherDao(), database.impactoDao()) }
    val authViewModel: AuthViewModel = viewModel()
    val catalogoViewModel: CatalogoViewModel = viewModel()
    val proveedorViewModel: ProveedorViewModel = viewModel()
    val vouchersViewModel: VouchersViewModel = viewModel(factory = viewModelFactory)
    val impactoViewModel: ImpactoViewModel = viewModel(factory = viewModelFactory)
    val authState by authViewModel.uiState.collectAsState()

    // Sincroniza la sesión activa (comercio y cliente)
    LaunchedEffect(authState.sesion) {
        val sesion = authState.sesion
        proveedorViewModel.configurarSesion(sesion?.idProveedor, sesion?.nombreComercio, sesion?.estadoVerificacion)
        vouchersViewModel.sincronizarHistorialVouchers(sesion?.email)
        impactoViewModel.configurarUsuarioActivo(sesion?.email)
    }
    var ultimoLoteSeleccionado by remember { mutableStateOf<LoteOferta?>(null) }

    val items = listOf(Screen.Ofertas, Screen.Mapa, Screen.Vouchers, Screen.Impacto)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val mostrarBarraInferior = currentRoute in items.map { it.route }

    Scaffold(
        bottomBar = {
            if (mostrarBarraInferior) {
                NavigationBar {
                    items.forEach { screen ->
                        NavigationBarItem(
                            icon = { Text(screen.icon) },
                            label = { Text(screen.title) },
                            selected = currentRoute == screen.route,
                            onClick = {
                                if (currentRoute != screen.route) {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "splash",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("splash") { SplashScreen(navController = navController) }
            composable("auth_menu") { AuthMenuScreen(navController = navController) }
            composable("iniciar_sesion") { LoginScreen(navController = navController, viewModel = authViewModel) }
            composable("registro") { RegistroScreen(navController = navController, viewModel = authViewModel) }
            composable("registro_proveedor") { RegistroProveedorScreen(navController = navController, viewModel = authViewModel) }
            composable("panel_proveedor") {
                PanelProveedorScreen(
                    navController = navController,
                    viewModel = proveedorViewModel,
                    onCerrarSesion = {
                        authViewModel.cerrarSesion()
                        proveedorViewModel.configurarSesion(null, null, null)
                        vouchersViewModel.configurarUsuarioActivo(null)
                        impactoViewModel.configurarUsuarioActivo(null)
                    }
                )
            }
            composable("producto_externo") {
                val productoExternoViewModel: ProductoExternoViewModel = viewModel()
                ProductoExternoScreen(navController = navController, viewModel = productoExternoViewModel)
            }

            composable(Screen.Ofertas.route) {
                CatalogoScreen(viewModel = catalogoViewModel, navController = navController)
            }
            composable(Screen.Mapa.route) {
                MapaOfertasScreen(viewModel = catalogoViewModel, navController = navController)
            }
            composable(Screen.Vouchers.route) {
                VouchersScreen(
                    viewModel = vouchersViewModel,
                    navController = navController,
                    emailUsuario = authState.sesion?.email
                )
            }
            composable(Screen.Impacto.route) {
                ImpactoScreen(viewModel = impactoViewModel)
            }
            composable("checkout") {
                val checkoutViewModel: CarritoCheckoutViewModel = viewModel()
                val lotes by catalogoViewModel.lotesVisibles.collectAsState()
                LaunchedEffect(ultimoLoteSeleccionado, lotes) {
                    checkoutViewModel.cargarDatosLote(ultimoLoteSeleccionado ?: lotes.firstOrNull())
                    checkoutViewModel.precargarComprador(authState.sesion?.nombre, authState.sesion?.email)
                }
                CarritoCheckoutScreen(viewModel = checkoutViewModel, navController = navController)
            }

            composable("publicar_lote") {
                PublicarLoteScreen(navController = navController, viewModel = proveedorViewModel)
            }

            composable("validar_voucher") {
                ValidarVoucherScreen(
                    navController = navController,
                    viewModel = vouchersViewModel,
                    idProveedor = authState.sesion?.idProveedor
                )
            }

            composable(
                route = "detalle_oferta/{loteId}",
                arguments = listOf(navArgument("loteId") { type = NavType.LongType })
            ) { backStackEntry ->
                val loteId = backStackEntry.arguments?.getLong("loteId") ?: 0L
                val lotes by catalogoViewModel.lotesVisibles.collectAsState()
                LaunchedEffect(loteId, lotes) {
                    lotes.find { it.idLote == loteId }?.let { ultimoLoteSeleccionado = it }
                }

                DetalleOfertaScreen(
                    viewModel = catalogoViewModel,
                    idLoteSeleccionado = loteId,
                    navController = navController
                )
            }
        }
    }
}