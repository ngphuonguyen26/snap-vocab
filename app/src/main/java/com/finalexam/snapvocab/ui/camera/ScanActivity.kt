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
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.utils.AlbumTarget
import com.finalexam.snapvocab.utils.ImageUtils
import com.finalexam.snapvocab.utils.Speaker
import com.finalexam.snapvocab.utils.collectWhenStarted
import com.finalexam.snapvocab.viewmodel.AppViewModelFactory
import com.finalexam.snapvocab.viewmodel.ScanStatus
import com.finalexam.snapvocab.viewmodel.ScanUiState
import com.finalexam.snapvocab.viewmodel.ScanViewModel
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

        binding.layoutCameraControls.visibility = if (inCamera) View.VISIBLE else View.GONE
        binding.viewScanFrame.visibility = if (inCamera) View.VISIBLE else View.GONE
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
            AppToast.makeText(this@ScanActivity, message, AppToast.LENGTH_LONG).show()

            if (summary.added > 0 && summary.mainDeckId > 0) {
                startActivity(Nav.words(this@ScanActivity, summary.mainDeckId, summary.mainDeckName))
                finish()
            } else {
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
