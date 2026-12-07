package com.finalexam.snapvocab.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import com.finalexam.snapvocab.ui.common.AppToast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.databinding.ActivityScanBinding
import com.finalexam.snapvocab.ui.common.Dialogs
import com.finalexam.snapvocab.ui.common.Motion
import com.finalexam.snapvocab.ui.common.SuccessPopup
import com.finalexam.snapvocab.ui.common.SoundFx
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.AlbumTarget
import com.finalexam.snapvocab.utils.ImageUtils
import com.finalexam.snapvocab.utils.Speaker
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.ScanStatus
import com.finalexam.snapvocab.viewmodel.ScanUiState
import com.finalexam.snapvocab.viewmodel.ScanViewModel
import android.animation.Animator
import com.finalexam.snapvocab.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Màn "Quét camera": chụp / chọn ảnh -> AI nhận diện -> chọn từ -> lưu vào bộ thẻ */
class ScanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanBinding
    private val viewModel: ScanViewModel by viewModels { AppViewModelFactory(this) }
    private lateinit var adapter: ScanResultAdapter
    private lateinit var speaker: Speaker

    private var imageCapture: ImageCapture? = null
    private var decks: List<DeckEntity> = emptyList()
    private var shownImagePath: String? = null

    // Hiệu ứng theo trạng thái: khung "thở" khi chờ chụp, vạch quét + mèo khi đang nhận diện
    private var lastStatus: ScanStatus? = null
    private var frameAnim: Animator? = null
    private var lineAnim: Animator? = null
    private var mascotAnim: Animator? = null
    private var dotsJob: Job? = null

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else {
            binding.txtScanSub.text = "Chưa có quyền camera. Bạn vẫn có thể chọn ảnh từ thư viện."
            AppToast.makeText(this, "Cần quyền camera để chụp ảnh", AppToast.LENGTH_LONG).show()
        }
    }

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val file = ImageUtils.copyUriToCache(this, uri)
        if (file == null) toast("Không đọc được ảnh này") else viewModel.analyze(file)
    }

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = viewModel.reset()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        speaker = Speaker(this)
        onBackPressedDispatcher.addCallback(this, backCallback)

        adapter = ScanResultAdapter(
            onToggle = { item -> viewModel.toggleItem(item.english) },
            onSpeak = { item -> if (!speaker.speak(item.english)) toast("Máy chưa có giọng đọc tiếng Anh") },
            onEdit = { item ->
                Dialogs.textInput(this, "Nghĩa của \"${item.english}\"", "Nghĩa tiếng Việt", item.vietnamese) {
                    viewModel.updateMeaning(item.english, it)
                }
            }
        )
        binding.rvResults.layoutManager = LinearLayoutManager(this)
        binding.rvResults.adapter = adapter

        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnCapture.setOnClickListener { takePhoto() }
        binding.btnGallery.setOnClickListener {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.btnRetake.setOnClickListener { viewModel.reset() }
        binding.btnSaveWords.setOnClickListener { saveWords() }

        collectWhenStarted(viewModel.decks) { list -> decks = list }
        collectWhenStarted(viewModel.state) { render(it) }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider)
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                // Ưu tiên camera sau, máy ảo / máy không có camera sau thì dùng camera trước
                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }
                if (selector == null) {
                    binding.txtScanSub.text = "Không tìm thấy camera. Hãy chọn ảnh từ thư viện."
                    return@addListener
                }

                provider.unbindAll()
                provider.bindToLifecycle(this, selector, preview, capture)
                imageCapture = capture
            } catch (e: Exception) {
                binding.txtScanSub.text = "Không mở được camera. Hãy chọn ảnh từ thư viện."
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture
        if (capture == null) {
            toast("Camera chưa sẵn sàng")
            return
        }
        val file = ImageUtils.newCaptureFile(this)
        binding.btnCapture.isEnabled = false
        Motion.flash(binding.viewFlash)
        SoundFx.play(com.finalexam.snapvocab.ui.common.SoundFx.Sfx.SHUTTER)
        Motion.pulse(binding.btnCapture)

        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    binding.btnCapture.isEnabled = true
                    viewModel.analyze(file)
                }

                override fun onError(exception: ImageCaptureException) {
                    binding.btnCapture.isEnabled = true
                    toast("Chụp ảnh thất bại: ${exception.message}")
                }
            }
        )
    }

    private fun render(state: ScanUiState) {
        val inCamera = state.status == ScanStatus.CAMERA
        backCallback.isEnabled = !inCamera

        val analyzing = state.status == ScanStatus.ANALYZING
        binding.layoutCameraControls.visibility = if (inCamera) View.VISIBLE else View.GONE
        binding.viewScanFrame.visibility = if (inCamera || analyzing) View.VISIBLE else View.GONE
        binding.layoutScanLine.visibility = if (analyzing) View.VISIBLE else View.GONE
        binding.txtScanHint.visibility = if (inCamera) View.VISIBLE else View.GONE
        binding.txtScanSub.visibility = if (inCamera) View.VISIBLE else View.GONE
        binding.layoutAnalyzing.visibility =
            if (state.status == ScanStatus.ANALYZING) View.VISIBLE else View.GONE
        binding.layoutResult.visibility =
            if (state.status == ScanStatus.RESULT || state.status == ScanStatus.ERROR) View.VISIBLE else View.GONE

        // Ảnh vừa chụp
        if (state.imagePath != shownImagePath) {
            shownImagePath = state.imagePath
            val bitmap = state.imagePath?.let { ImageUtils.loadBitmap(it) }
            binding.imgCaptured.setImageBitmap(bitmap)
        }
        binding.imgCaptured.visibility = if (inCamera || shownImagePath == null) View.GONE else View.VISIBLE

        if (state.status != lastStatus) {
            lastStatus = state.status
            playStatusMotion(state.status)
        }

        if (inCamera || state.status == ScanStatus.ANALYZING) return

        adapter.submitList(state.items)
        val selected = state.items.count { it.selected }
        binding.txtResultTitle.text = when {
            state.status == ScanStatus.ERROR -> "Có lỗi xảy ra"
            state.items.isEmpty() -> "Không nhận ra vật thể"
            else -> {
                val savedCount = state.items.count { it.alreadySaved }
                "Tìm thấy ${state.items.size} từ" + if (savedCount > 0) " · $savedCount từ đã lưu" else ""
            }
        }
        binding.txtSource.text = state.source?.label.orEmpty()
        binding.txtSource.visibility = if (state.source == null) View.GONE else View.VISIBLE
        binding.txtResultMessage.text = state.message
        binding.txtResultMessage.visibility = if (state.message.isNullOrBlank()) View.GONE else View.VISIBLE
        binding.btnSaveWords.visibility = if (state.items.isEmpty()) View.GONE else View.VISIBLE
        binding.btnSaveWords.isEnabled = selected > 0
        binding.btnSaveWords.text = if (selected > 0) "Lưu $selected từ…" else "Chọn từ để lưu"
    }

    /** Đổi trạng thái thì đổi hiệu ứng: chỉ chạy đúng hiệu ứng của trạng thái hiện tại */
    private fun playStatusMotion(status: ScanStatus) {
        stopMotion()
        binding.viewScanFrame.scaleX = 1f
        binding.viewScanFrame.scaleY = 1f
        when (status) {
            ScanStatus.CAMERA -> frameAnim = Motion.breathe(binding.viewScanFrame)
            ScanStatus.ANALYZING -> {
                Motion.popIn(binding.layoutAnalyzing)
                mascotAnim = Motion.bob(binding.imgScanMascot)
                binding.layoutScanLine.post {
                    val travel = (binding.layoutScanLine.height - binding.viewScanLine.height).toFloat()
                    lineAnim = Motion.sweep(binding.viewScanLine, travel)
                }
                dotsJob = lifecycleScope.launch {
                    var dots = 1
                    while (true) {
                        binding.txtAnalyzing.text = "AI đang nhận diện" + ".".repeat(dots)
                        dots = dots % 3 + 1
                        delay(450)
                    }
                }
            }
            else -> {
                // Khung kết quả trượt lên, các từ tìm được lần lượt hiện ra
                Motion.slideUp(binding.layoutResult, distanceDp = 120f, duration = 320)
                binding.rvResults.scheduleLayoutAnimation()
            }
        }
    }

    private fun stopMotion() {
        listOf(frameAnim, lineAnim, mascotAnim).forEach { Motion.stop(it) }
        frameAnim = null
        lineAnim = null
        mascotAnim = null
        dotsJob?.cancel()
        dotsJob = null
        binding.viewScanLine.translationY = 0f
        binding.imgScanMascot.translationY = 0f
    }

    override fun onStop() {
        super.onStop()
        // Ra khỏi màn hình thì dừng animation lặp; quay lại sẽ chạy lại theo trạng thái
        stopMotion()
        lastStatus = null
    }

    /** Mở cửa sổ "Lưu vào bộ thẻ (album)" */
    private fun saveWords() {
        val selected = viewModel.state.value.items.filter { it.selected }
        if (selected.isEmpty()) return
        SaveAlbumSheet(
            activity = this,
            selectedItems = selected,
            decks = decks,
            onAlbumChanged = { english, target -> viewModel.setAlbum(english, target) },
            onSave = { manualTarget -> doSave(manualTarget) }
        ).show()
    }

    private fun doSave(manualTarget: AlbumTarget?) {
        binding.btnSaveWords.isEnabled = false
        lifecycleScope.launch {
            val summary = viewModel.saveSelected(manualTarget)
            val message = buildString {
                append(if (summary.added > 0) "Đã lưu ${summary.added} từ" else "Không có từ mới nào được lưu")
                if (summary.createdDecks.isNotEmpty()) append(" · tạo bộ mới: ${summary.createdDecks.joinToString()}")
                if (summary.duplicated > 0) append(" (${summary.duplicated} từ đã có sẵn)")
            }
            if (summary.added > 0) {
                // Lưu được từ mới: pop-up chúc mừng rồi mới sang bộ thẻ
                val details = buildList {
                    if (summary.createdDecks.isNotEmpty()) add("Tạo bộ mới: ${summary.createdDecks.joinToString()}")
                    if (summary.duplicated > 0) add("${summary.duplicated} từ đã có sẵn")
                }.joinToString("\n").ifEmpty { "Vào bộ thẻ để học ngay nhé" }
                SuccessPopup.show(this@ScanActivity, R.drawable.mascot_turtle_happy, "Đã lưu ${summary.added} từ!", details) {
                    if (summary.mainDeckId > 0) {
                        startActivity(Nav.words(this@ScanActivity, summary.mainDeckId, summary.mainDeckName))
                        finish()
                    } else {
                        binding.btnSaveWords.isEnabled = true
                    }
                }
            } else {
                AppToast.makeText(this@ScanActivity, message, AppToast.LENGTH_LONG).show()
                binding.btnSaveWords.isEnabled = true
            }
        }
    }

    private fun toast(message: String) = AppToast.makeText(this, message, AppToast.LENGTH_SHORT).show()

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }
}
