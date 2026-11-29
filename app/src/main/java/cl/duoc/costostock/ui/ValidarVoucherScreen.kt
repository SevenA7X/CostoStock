package cl.duoc.costostock.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import cl.duoc.costostock.viewmodel.EstadoValidacion
import cl.duoc.costostock.viewmodel.VouchersViewModel
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValidarVoucherScreen(navController: NavController, viewModel: VouchersViewModel, idProveedor: Long?) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var codigoManual by remember { mutableStateOf("") }
    val validacion by viewModel.validacion.collectAsState()
    LaunchedEffect(Unit) { viewModel.reiniciarValidacion() }
    var permisoConcedido by remember { mutableStateOf(false) }

    // Solicitador de permisos de cámara
    val launcherPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { esConcedido ->
        permisoConcedido = esConcedido
    }

    LaunchedEffect(Unit) {
        launcherPermiso.launch(Manifest.permission.CAMERA)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Escanear Voucher") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (permisoConcedido) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }

                                val barcodeScanner = BarcodeScanning.getClient(
                                    BarcodeScannerOptions.Builder()
                                        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                        .build()
                                )

                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                imageAnalysis.setAnalyzer(Executors.newSingleThreadExecutor()) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null) {
                                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                        barcodeScanner.process(image)
                                            .addOnSuccessListener { barcodes ->
                                                for (barcode in barcodes) {
                                                    barcode.rawValue?.let { valor ->
                                                        // POST /api/vouchers/validar (el VM ignora lecturas repetidas)
                                                        viewModel.validarYEntregarVoucher(valor, idProveedor) {
                                                            Toast.makeText(context, "✅ ¡Voucher Validado Exitosamente!", Toast.LENGTH_LONG).show()
                                                        }
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    } else {
                                        imageProxy.close()
                                    }
                                }

                                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                                try {
                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        cameraSelector,
                                        preview,
                                        imageAnalysis
                                    )
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }, ContextCompat.getMainExecutor(ctx))

                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                ResultadoValidacion(validacion, onReintentar = { viewModel.reiniciarValidacion() })
                IngresoManual(codigoManual, { codigoManual = it }) {
                    viewModel.reiniciarValidacion()
                    viewModel.validarYEntregarVoucher(codigoManual, idProveedor)
                }
            } else {
                Text(
                    "Se requiere permiso de cámara para escanear. Puedes ingresar el código a mano:",
                    modifier = Modifier.padding(16.dp)
                )
                ResultadoValidacion(validacion, onReintentar = { viewModel.reiniciarValidacion() })
                IngresoManual(codigoManual, { codigoManual = it }) {
                    viewModel.reiniciarValidacion()
                    viewModel.validarYEntregarVoucher(codigoManual, idProveedor)
                }
            }
        }
    }
}

@Composable
private fun ResultadoValidacion(estado: EstadoValidacion, onReintentar: () -> Unit) {
    val (texto, color) = when (estado) {
        EstadoValidacion.Esperando -> "Apuntando al QR..." to MaterialTheme.colorScheme.secondaryContainer
        EstadoValidacion.Validando -> "Validando con ms-transacciones..." to MaterialTheme.colorScheme.secondaryContainer
        is EstadoValidacion.Entregado ->
            ("✅ Voucher ${estado.codigo} entregado (${estado.unidades} un.)" +
                if (estado.requiereMayorEdad) "\n⚠️ Verificar cédula: producto para mayores de 18" else "") to
                MaterialTheme.colorScheme.primaryContainer
        is EstadoValidacion.Rechazado -> "❌ ${estado.motivo}" to MaterialTheme.colorScheme.errorContainer
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = texto, style = MaterialTheme.typography.titleMedium)
            if (estado is EstadoValidacion.Entregado || estado is EstadoValidacion.Rechazado) {
                TextButton(onClick = onReintentar) { Text("Escanear otro") }
            }
        }
    }
}

@Composable
private fun IngresoManual(codigo: String, onCambio: (String) -> Unit, onValidar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = codigo,
            onValueChange = { onCambio(it.uppercase().trim()) },
            label = { Text("Código manual (ej. CS-DEMO-0002)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Button(onClick = onValidar, enabled = codigo.isNotBlank()) { Text("Validar") }
    }
}
