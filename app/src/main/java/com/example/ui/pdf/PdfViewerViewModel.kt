package com.example.ui.pdf

import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PdfDocumentInfo
import com.example.data.model.ProfilePartItem
import com.example.data.pdf.PdfRenderController
import com.example.data.repository.EquipmentRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

data class PdfViewerUiState(
    val isLoading: Boolean = true,
    val activeDocument: PdfDocumentInfo? = null,
    val availableDocuments: List<PdfDocumentInfo> = emptyList(),
    val unitParts: List<ProfilePartItem> = emptyList(),
    val unitLabel: String = "",
    val currentPage: Int = 0,
    val pageCount: Int = 0,
    val renderedBitmap: Bitmap? = null,
    val thumbnails: Map<Int, Bitmap> = emptyMap(),
    val errorMessage: String? = null
)

class PdfViewerViewModel(
    private val initialPdfId: Long,
    private val profileId: Long?,
    private val repository: EquipmentRepository
) : ViewModel() {

    private var controller: PdfRenderController? = null
    private var openJob: Job? = null

    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    init {
        loadContext()
    }

    private fun loadContext() {
        openJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val docs: List<PdfDocumentInfo>
            val parts: List<ProfilePartItem>
            val label: String

            if (profileId != null && profileId > 0L) {
                val detail = repository.observeProfileDetail(profileId).firstOrNull()
                docs = detail?.pdfs.orEmpty()
                parts = detail?.parts.orEmpty()
                label = if (detail != null) "Unit #${detail.unitNumber} · ${detail.brand} ${detail.model}" else ""
            } else {
                val single = repository.getPdfDocument(initialPdfId)
                docs = if (single != null) listOf(single) else emptyList()
                parts = emptyList()
                label = single?.title.orEmpty()
            }

            val selected = docs.firstOrNull { it.id == initialPdfId }
                ?: repository.getPdfDocument(initialPdfId)
                ?: docs.firstOrNull()

            _uiState.value = _uiState.value.copy(
                availableDocuments = if (selected != null && docs.none { it.id == selected.id }) listOf(selected) + docs else docs,
                unitParts = parts,
                unitLabel = label
            )

            if (selected == null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "PDF breakdown document could not be found."
                )
            } else {
                openDocument(selected)
            }
        }
    }

    fun selectDocument(doc: PdfDocumentInfo) {
        if (_uiState.value.activeDocument?.id == doc.id && _uiState.value.renderedBitmap != null) return
        openJob?.cancel()
        openJob = viewModelScope.launch { openDocument(doc) }
    }

    private suspend fun openDocument(doc: PdfDocumentInfo) {
        controller?.close()
        controller = null

        _uiState.value = _uiState.value.copy(
            isLoading = true,
            activeDocument = doc,
            currentPage = 0,
            pageCount = 0,
            renderedBitmap = null,
            thumbnails = emptyMap(),
            errorMessage = null
        )

        val file = repository.resolvePdfFile(doc.relativePath)
        val newController = PdfRenderController(file)
        controller = newController
        newController.open()
            .onSuccess { count ->
                _uiState.value = _uiState.value.copy(pageCount = count)
                renderCurrentPage(0)
                loadThumbnails(count)
            }
            .onFailure { err ->
                newController.close()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = err.message ?: "Unable to render offline PDF file."
                )
            }
    }

    fun goToPage(pageIndex: Int) {
        val count = _uiState.value.pageCount
        if (count <= 0) return
        val clamped = pageIndex.coerceIn(0, count - 1)
        if (clamped == _uiState.value.currentPage && _uiState.value.renderedBitmap != null) return
        viewModelScope.launch { renderCurrentPage(clamped) }
    }

    fun nextPage() = goToPage(_uiState.value.currentPage + 1)
    fun prevPage() = goToPage(_uiState.value.currentPage - 1)

    private suspend fun renderCurrentPage(pageIndex: Int) {
        val ctrl = controller ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, currentPage = pageIndex)
        val bmp = ctrl.renderPage(pageIndex, targetWidthPx = 1500)
        if (controller !== ctrl || _uiState.value.currentPage != pageIndex) return
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            renderedBitmap = bmp,
            errorMessage = if (bmp == null) "Could not render page ${pageIndex + 1}." else null
        )
    }

    private fun loadThumbnails(count: Int) {
        val ctrl = controller ?: return
        viewModelScope.launch {
            val map = mutableMapOf<Int, Bitmap>()
            for (idx in 0 until minOf(count, 16)) {
                ctrl.renderPage(idx, targetWidthPx = 280)?.let { bmp ->
                    map[idx] = bmp
                }
            }
            if (controller === ctrl) _uiState.value = _uiState.value.copy(thumbnails = map)
        }
    }

    fun buildShareIntent(): Intent? {
        val doc = _uiState.value.activeDocument ?: return null
        return repository.pdfStorageManager.buildShareIntent(doc.relativePath, doc.title)
    }

    fun buildExternalViewIntent(): Intent? {
        val doc = _uiState.value.activeDocument ?: return null
        return repository.pdfStorageManager.buildExternalViewIntent(doc.relativePath)
    }

    override fun onCleared() {
        controller?.close()
        controller = null
        super.onCleared()
    }
}
