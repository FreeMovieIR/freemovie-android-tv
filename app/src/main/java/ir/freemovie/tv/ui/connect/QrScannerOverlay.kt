package ir.freemovie.tv.ui.connect

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.tv.material3.Text
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import ir.freemovie.tv.core.designsystem.theme.FmColors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrScannerOverlay(
    onQrScanned: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5020617)),
    ) {
        if (hasCameraPermission && cameraError == null) {
            Camera2QrPreview(
                context = context,
                onQrScanned = onQrScanned,
                onError = { cameraError = it },
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = cameraError ?: "برای اسکن کد QR تلویزیون، دسترسی به دوربین لازم است.",
                    color = FmColors.TextPrimary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
                if (cameraError == null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(FmColors.Accent)
                            .clickable { permissionLauncher.launch(Manifest.permission.CAMERA) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text("اجازه دسترسی به دوربین", color = Color(0xFF0B0F19), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color(0xAA020617))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "اسکن QR کد تلویزیون",
                color = FmColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(FmColors.Surface)
                    .border(1.dp, FmColors.Border, RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("بستن", color = FmColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Viewfinder frame
        if (hasCameraPermission && cameraError == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(2.5.dp, FmColors.Accent, RoundedCornerShape(22.dp)),
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "دوربین را روبه‌روی QR کد داخل «تنظیمات ← ریموت موبایل» تلویزیون بگیرید",
                    color = FmColors.TextPrimary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 28.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xB3020617))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2QrPreview(
    context: Context,
    onQrScanned: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val scannedOnce = remember { AtomicBoolean(false) }
    val reader = remember {
        MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                ),
            )
        }
    }

    val controller = remember { Camera2Controller(context, reader, scannedOnce, onQrScanned, onError) }

    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        controller.openCamera(surface)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        controller.release()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

private class Camera2Controller(
    private val context: Context,
    private val qrReader: MultiFormatReader,
    private val scannedOnce: AtomicBoolean,
    private val onQrScanned: (String) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var lastDecodeAttemptMs = 0L

    @SuppressLint("MissingPermission")
    fun openCamera(surfaceTexture: SurfaceTexture) {
        if (cameraDevice != null) return
        val thread = HandlerThread("QrScannerThread").also { it.start() }
        backgroundThread = thread
        val handler = Handler(thread.looper)
        backgroundHandler = handler

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: run {
            onError("دوربین در دسترس نیست.")
            return
        }
        val cameraId = runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull()
        }.getOrNull()

        if (cameraId == null) {
            onError("دوربین مناسبی پیدا نشد.")
            return
        }

        val width = 640
        val height = 480
        surfaceTexture.setDefaultBufferSize(width, height)
        val previewSurface = Surface(surfaceTexture)

        val imgReader = ImageReader.newInstance(width, height, ImageFormat.YUV_420_888, 2).apply {
            setOnImageAvailableListener({ r ->
                val image = runCatching { r.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                try {
                    if (scannedOnce.get()) return@setOnImageAvailableListener
                    val now = System.currentTimeMillis()
                    if (now - lastDecodeAttemptMs < 180L) return@setOnImageAvailableListener
                    lastDecodeAttemptMs = now

                    val yPlane = image.planes[0]
                    val buffer = yPlane.buffer
                    val data = ByteArray(buffer.remaining())
                    buffer.get(data)
                    val rowStride = yPlane.rowStride
                    val imgW = image.width
                    val imgH = image.height
                    val source = PlanarYUVLuminanceSource(
                        data,
                        rowStride,
                        imgH,
                        0,
                        0,
                        imgW.coerceAtMost(rowStride),
                        imgH,
                        false,
                    )
                    val bitmap = BinaryBitmap(HybridBinarizer(source))
                    val result = runCatching { qrReader.decodeWithState(bitmap) }.getOrNull()
                    qrReader.reset()
                    val text = result?.text
                    if (!text.isNullOrBlank() && scannedOnce.compareAndSet(false, true)) {
                        Handler(context.mainLooper).post { onQrScanned(text) }
                    }
                } finally {
                    image.close()
                }
            }, handler)
        }
        imageReader = imgReader

        runCatching {
            cameraManager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        cameraDevice = camera
                        createSession(camera, previewSurface, imgReader.surface, handler)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        cameraDevice = null
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        cameraDevice = null
                        Handler(context.mainLooper).post { onError("خطا در باز کردن دوربین.") }
                    }
                },
                handler,
            )
        }.onFailure {
            onError("باز کردن دوربین ممکن نشد.")
        }
    }

    @Suppress("DEPRECATION")
    private fun createSession(
        camera: CameraDevice,
        previewSurface: Surface,
        readerSurface: Surface,
        handler: Handler,
    ) {
        val requestBuilder = runCatching {
            camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
                addTarget(readerSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }
        }.getOrNull() ?: return

        runCatching {
            camera.createCaptureSession(
                listOf(previewSurface, readerSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        captureSession = session
                        runCatching {
                            session.setRepeatingRequest(requestBuilder.build(), null, handler)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Handler(context.mainLooper).post { onError("تنظیم پیش‌نمایش دوربین ناموفق بود.") }
                    }
                },
                handler,
            )
        }
    }

    fun release() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { imageReader?.close() }
        imageReader = null
        backgroundThread?.quitSafely()
        backgroundThread = null
        backgroundHandler = null
    }
}
