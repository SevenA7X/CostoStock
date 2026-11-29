package cl.duoc.costostock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import cl.duoc.costostock.repository.ProductoExterno
import cl.duoc.costostock.viewmodel.ProductoExternoViewModel
import coil.compose.AsyncImage

// Pantalla que muestra los datos de la API EXTERNA Open Food Facts (IE 3.1.4)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductoExternoScreen(navController: NavController, viewModel: ProductoExternoViewModel) {
    val estado by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Consultar producto", fontWeight = FontWeight.Bold)
                        Text(
                            "API externa · Open Food Facts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                "Escribe el código de barras de un producto envasado para ver su información nutricional y su huella de carbono.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = estado.codigo,
                onValueChange = viewModel::onCodigoChange,
                label = { Text("Código de barras (EAN)") },
                placeholder = { Text("ej. 3017620422003") },
                singleLine = true,
                isError = estado.error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.buscar() }),
                trailingIcon = {
                    if (estado.codigo.isNotEmpty()) {
                        IconButton(onClick = viewModel::limpiar) { Icon(Icons.Default.Clear, contentDescription = "Limpiar") }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            Button(
                onClick = viewModel::buscar,
                enabled = !estado.cargando,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (estado.cargando) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Buscar en Open Food Facts")
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("Prueba con:", style = MaterialTheme.typography.labelMedium)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ProductoExternoViewModel.EJEMPLOS.forEach { (codigo, nombre) ->
                    AssistChip(onClick = { viewModel.usarEjemplo(codigo) }, label = { Text(nombre) })
                }
            }

            estado.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            estado.producto?.let {
                Spacer(Modifier.height(16.dp))
                TarjetaProducto(it)
            }

            if (estado.historial.size > 1) {
                Spacer(Modifier.height(20.dp))
                Text("Consultados recientemente", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                estado.historial.drop(1).forEach { p ->
                    TextButton(onClick = { viewModel.usarEjemplo(p.codigoBarras) }) {
                        Text("${p.nombre} · ${p.codigoBarras}")
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaProducto(p: ProductoExterno) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (p.imagenUrl != null) {
                    AsyncImage(
                        model = p.imagenUrl,
                        contentDescription = p.nombre,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Public, contentDescription = null) }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(p.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    p.marca?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    p.cantidad?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text("EAN ${p.codigoBarras}", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InsigniaNota("Nutri-Score", p.nutriScore)
                InsigniaNota("Eco-Score", p.ecoScore)
            }

            Spacer(Modifier.height(12.dp))
            Text("Huella de carbono", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(p.huellaTexto, style = MaterialTheme.typography.bodyLarge, color = Color(0xFF2E7D32))
            Text(
                "Cada unidad rescatada en CostoStock evita que esta huella se pierda como desperdicio.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            p.categorias?.let {
                Spacer(Modifier.height(10.dp))
                Text("Categorías: $it", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            Text("Fuente: world.openfoodfacts.org", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun InsigniaNota(titulo: String, nota: String?) {
    val color = when (nota?.firstOrNull()) {
        'a' -> Color(0xFF1E8F4E)
        'b' -> Color(0xFF7AC547)
        'c' -> Color(0xFFF2C12E)
        'd' -> Color(0xFFEF8C2F)
        'e', 'f' -> Color(0xFFE63E11)
        else -> Color.Gray
    }
    Surface(color = color, shape = RoundedCornerShape(10.dp)) {
        Text(
            text = "$titulo: ${nota?.uppercase()?.replace("-PLUS", "+") ?: "s/d"}",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
