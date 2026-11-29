package cl.duoc.costostock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import cl.duoc.costostock.network.LotePublicadoDto
import cl.duoc.costostock.viewmodel.ProveedorViewModel
import java.text.NumberFormat
import java.util.Locale

private val VERDE = Color(0xFF2E7D32)
private fun pesos(valor: Int): String =
    "$" + NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CL")).format(valor)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelProveedorScreen(
    navController: NavController,
    viewModel: ProveedorViewModel,
    onCerrarSesion: () -> Unit = {}
) {
    val estado by viewModel.panelState.collectAsState()
    var loteAEditar by remember { mutableStateOf<LotePublicadoDto?>(null) }
    var loteARetirar by remember { mutableStateOf<LotePublicadoDto?>(null) }
    val snackbar = remember { SnackbarHostState() }

    // GET métricas + mis lotes cada vez que se entra al panel
    LaunchedEffect(estado.idProveedor) { if (estado.idProveedor != null) viewModel.cargarPanel() }

    LaunchedEffect(estado.mensaje, estado.error) {
        (estado.mensaje ?: estado.error)?.let {
            snackbar.showSnackbar(it)
            viewModel.limpiarMensajes()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Panel de Comercio", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${estado.nombreComercio} • " +
                                if (estado.verificado) "Verificado" else "Verificación ${estado.estadoVerificacion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (estado.verificado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.cargarPanel() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                    }
                    IconButton(onClick = {
                        onCerrarSesion()
                        navController.navigate("auth_menu") { popUpTo(0) { inclusive = true } }
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Cerrar Sesión",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    viewModel.reiniciarFormulario()
                    navController.navigate("publicar_lote")
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Publicar Lote", fontWeight = FontWeight.Bold) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (estado.cargando) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            // MÉTRICAS (GET /api/proveedores/{id}/metricas)
            val m = estado.metricas
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TarjetaMetrica(
                    modifier = Modifier.weight(1f),
                    icono = Icons.Default.TrendingUp,
                    titulo = "Ventas Mes",
                    valor = pesos(m?.ventasMesActual ?: 0),
                    detalle = "Líquido acumulado ${pesos(m?.montoLiquidoTotalAcumulado ?: 0)}",
                    color = MaterialTheme.colorScheme.primaryContainer
                )
                TarjetaMetrica(
                    modifier = Modifier.weight(1f),
                    icono = Icons.Default.Eco,
                    titulo = "CO2 Evitado",
                    valor = "%.1f kg".format(m?.totalKgCo2Evitado ?: 0.0),
                    detalle = "≈ ${m?.equivalenciaArbolesPlantados ?: 0} árboles/año",
                    color = MaterialTheme.colorScheme.secondaryContainer
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Vouchers pendientes: ${m?.vouchersPendientes ?: 0} · entregados: ${m?.vouchersEntregados ?: 0}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            AccionPanel(
                icono = Icons.Default.QrCodeScanner,
                titulo = "Escanear Voucher de Cliente",
                subtitulo = "Validar entrega inmediata en local",
                color = VERDE,
                onClick = { navController.navigate("validar_voucher") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            AccionPanel(
                icono = Icons.Default.Search,
                titulo = "Consultar producto",
                subtitulo = "API externa Open Food Facts por código de barras",
                color = MaterialTheme.colorScheme.tertiary,
                onClick = { navController.navigate("producto_externo") }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // MIS LOTES (GET /api/lotes?idProveedor=)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mis Lotes Publicados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        text = "${estado.lotes.size} Activos",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (estado.lotes.isEmpty() && !estado.cargando) {
                Text(
                    text = "Aún no tienes lotes activos. Publica el primero con el botón inferior.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(estado.lotes, key = { it.id }) { lote ->
                    TarjetaLote(
                        lote = lote,
                        onEditar = { loteAEditar = lote },
                        onRetirar = { loteARetirar = lote }
                    )
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    loteAEditar?.let { lote ->
        DialogoEditarLote(
            lote = lote,
            onCancelar = { loteAEditar = null },
            onGuardar = { stock, monto ->
                viewModel.editarLote(lote, stock, monto)
                loteAEditar = null
            }
        )
    }

    loteARetirar?.let { lote ->
        AlertDialog(
            onDismissRequest = { loteARetirar = null },
            title = { Text("Retirar lote") },
            text = { Text("\"${lote.nombre}\" dejará de aparecer en el catálogo. Los vouchers ya emitidos se mantienen.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.retirarLote(lote.id)
                    loteARetirar = null
                }) { Text("Retirar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { loteARetirar = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun TarjetaMetrica(
    modifier: Modifier,
    icono: ImageVector,
    titulo: String,
    valor: String,
    detalle: String,
    color: Color
) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = color), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icono, contentDescription = null, modifier = Modifier.size(18.dp), tint = VERDE)
                Spacer(modifier = Modifier.width(4.dp))
                Text(titulo, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(valor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(detalle, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun AccionPanel(icono: ImageVector, titulo: String, subtitulo: String, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = color,
        contentColor = Color.White,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icono, contentDescription = null, modifier = Modifier.size(22.dp), tint = Color.White)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
private fun TarjetaLote(lote: LotePublicadoDto, onEditar: () -> Unit, onRetirar: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(lote.nombre, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "${lote.stock} un. disponibles · ${lote.estado?.replace("_", " ") ?: ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "%.2f kg CO₂/un. · %s".format(
                        lote.kgCo2Evitado,
                        if (lote.fuenteCo2 == "OPEN_FOOD_FACTS") "Open Food Facts" else "estimado"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(pesos(lote.precioOferta), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = VERDE)
                Row {
                    IconButton(onClick = onEditar, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar lote")
                    }
                    IconButton(onClick = onRetirar, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Retirar lote", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

// PUT /api/lotes/{id}: actualiza stock y monto líquido
@Composable
private fun DialogoEditarLote(lote: LotePublicadoDto, onCancelar: () -> Unit, onGuardar: (Int, Int) -> Unit) {
    var stock by remember { mutableStateOf(lote.stock.toString()) }
    var monto by remember { mutableStateOf(lote.montoLiquido.toString()) }
    val stockInt = stock.toIntOrNull() ?: 0
    val montoInt = monto.toIntOrNull() ?: 0

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Editar ${lote.nombre}") },
        text = {
            Column {
                OutlinedTextField(
                    value = stock,
                    onValueChange = { stock = it.filter(Char::isDigit).take(6) },
                    label = { Text("Stock (unidades)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = monto,
                    onValueChange = { monto = it.filter(Char::isDigit).take(9) },
                    label = { Text("Monto líquido (CLP)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    supportingText = { Text("Precio oferta: ${pesos(montoInt + Math.round(montoInt * 0.10).toInt())}") }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(stockInt, montoInt) }, enabled = stockInt > 0 && montoInt > 0) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}
