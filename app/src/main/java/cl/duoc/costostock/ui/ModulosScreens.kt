package cl.duoc.costostock.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import cl.duoc.costostock.model.VoucherRetiro
import cl.duoc.costostock.viewmodel.FactoresImpacto
import cl.duoc.costostock.viewmodel.ImpactoViewModel
import cl.duoc.costostock.viewmodel.VouchersViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VouchersScreen(
    viewModel: VouchersViewModel,
    navController: NavController,
    emailUsuario: String? = null
) {
    val vouchers by viewModel.vouchers.collectAsState()

    LaunchedEffect(emailUsuario) {
        viewModel.sincronizarHistorialVouchers(emailUsuario)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis Vouchers", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { navController.navigate("validar_voucher") }) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Validar Voucher",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (vouchers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Aún no tienes vouchers de compra.", color = Color.Gray)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                items(vouchers) { voucher ->
                    VoucherTicket(voucher = voucher)
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun VoucherTicket(voucher: VoucherRetiro) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. HEADER: ESTADO Y FECHA
            Text(
                text = "LISTO PARA RETIRO",
                color = Color(0xFF2E7D32),
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Text(
                text = "Emitido: ${formatearFecha(voucher.fechaEmisionMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 2. SECCIÓN DEL QR
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                ImagenQRReal(
                    codigo = voucher.codigoOrdenQR,
                    modifier = Modifier.size(140.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = voucher.codigoOrdenQR,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(16.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
                drawLine(
                    color = Color.LightGray,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // 3. INSTRUCCIONES DE RETIRO
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = "Retirar en:", color = Color.Gray, fontSize = 12.sp)
                Text(text = voucher.nombreComercio, fontWeight = FontWeight.Bold, fontSize = 16.sp)

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                    Text(text = voucher.direccionExactaRetiro, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp))
                }
                Text(
                    text = "Horario: ${voucher.horarioValidoRetiro}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE65100),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color.LightGray)
            Spacer(modifier = Modifier.height(16.dp))

            // 4. DATOS DEL CLIENTE
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = "Datos del Comprador:", color = Color.Gray, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                    Text(
                        text = voucher.comprador.nombreCompleto,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color.LightGray)
            Spacer(modifier = Modifier.height(16.dp))

            // 5. RESUMEN DE LA ORDEN
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(0.65f)) {
                    Text(text = "Producto:", color = Color.Gray, fontSize = 12.sp)
                    Text(
                        text = "${voucher.nombreProducto} (x${voucher.cantidadUnidades})",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(0.35f)
                ) {
                    Text(
                        text = "Total Pagado:",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "$${voucher.montoTotalPagado}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 6. FOOTER: IMPACTO AMBIENTAL Y ALERTAS
            if (voucher.requiereVerificacionMayorEdad) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = "+18", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(
                        text = " Requiere presentar Cédula de Identidad (+18)",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE8F5E9), RoundedCornerShape(8.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🌱 Con esta compra evitaste ${voucher.kgCo2Evitado} kg de CO2",
                    color = Color(0xFF2E7D32),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private val LOCALE_CL: Locale = Locale.forLanguageTag("es-CL")

private fun formato(valor: Double, decimales: Int = 1): String =
    String.format(LOCALE_CL, "%." + decimales + "f", valor)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImpactoScreen(viewModel: ImpactoViewModel) {
    val estado by viewModel.estado.collectAsState()

    val kgAnimado by animateFloatAsState(
        targetValue = estado.totalKgCo2Evitado.toFloat(),
        animationSpec = tween(durationMillis = 1000),
        label = "kgCo2Animado"
    )
    val progresoAnimado by animateFloatAsState(
        targetValue = estado.progresoSiguienteArbol,
        animationSpec = tween(durationMillis = 800),
        label = "progresoArbolAnimado"
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text("Mi Impacto Ambiental", fontWeight = FontWeight.Bold) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("CO2 evitado", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = formato(kgAnimado.toDouble()) + " kg",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Estimación según tus compras", style = MaterialTheme.typography.bodySmall)
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Nivel: " + estado.nivel.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progresoAnimado },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Te faltan " + formato(estado.kgParaSiguienteArbol) + " kg de CO2 para completar tu próximo árbol",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TarjetaMetrica("Árboles equivalentes", formato(estado.arbolesEquivalentes, 2), Modifier.weight(1f))
                TarjetaMetrica("Km en auto evitados", formato(estado.kmAutoEquivalentes, 1), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TarjetaMetrica("Lotes salvados", estado.lotesSalvados.toString(), Modifier.weight(1f))
                TarjetaMetrica("Comercios apoyados", estado.comerciosApoyados.toString(), Modifier.weight(1f))
            }

            if (estado.lotesSalvados == 0) {
                Text(
                    text = "Aún no tienes impacto registrado. Reserva tu primera oferta para empezar a sumar.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = "Valores estimados. Equivalencias referenciales: 1 árbol = " +
                        FactoresImpacto.KG_CO2_POR_ARBOL.toInt() + " kg de CO2 al año; 1 km en auto = " +
                        formato(FactoresImpacto.KG_CO2_POR_KM_AUTO, 2) + " kg de CO2.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun TarjetaMetrica(titulo: String, valor: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(valor, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(titulo, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
    }
}

private fun formatearFecha(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}