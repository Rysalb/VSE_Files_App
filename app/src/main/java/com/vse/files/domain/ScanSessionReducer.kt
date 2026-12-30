package com.vse.files.domain

enum class FilterPreset {
    ORIGINAL,
    MAGIC_COLOR,
    GRAYSCALE,
    CRISP_BW
}

enum class ScanStatus {
    IDLE,
    CAPTURING,
    CROPPING,
    ENHANCING,
    REVIEWING,
    EXPORTING,
    ERROR
}

data class ScanPage(
    val id: String,
    val sourceUri: String,
    val quad: DocumentQuad = DocumentQuad.DEFAULT_MARGIN,
    val rotationSteps: Int = 0,
    val filter: FilterPreset = FilterPreset.MAGIC_COLOR,
    val brightness: Int = 0,
    val contrast: Int = 100
) {
    init {
        require(rotationSteps in 0..3) { "rotationSteps must be in 0..3" }
        require(brightness in -50..50) { "brightness must be in -50..50" }
        require(contrast in 50..150) { "contrast must be in 50..150" }
    }
}

data class ExportReceipt(
    val documentId: String,
    val title: String,
    val pageCount: Int,
    val filePath: String
)

data class ScanSessionState(
    val status: ScanStatus = ScanStatus.IDLE,
    val pages: List<ScanPage> = emptyList(),
    val activePageIndex: Int = -1,
    val lastExport: ExportReceipt? = null,
    val errorMessage: String? = null
) {
    fun isValidInvariant(): Boolean {
        val indexValid = if (pages.isEmpty()) {
            activePageIndex == -1
        } else {
            activePageIndex in pages.indices
        }
        val quadsValid = pages.all { QuadGeometry.isValidQuad(it.quad) }
        val paramsValid = pages.all {
            it.rotationSteps in 0..3 &&
                it.brightness in -50..50 &&
                it.contrast in 50..150
        }
        return indexValid && quadsValid && paramsValid
    }
}

sealed interface ScanEvent {
    data object StartSession : ScanEvent
    data class CapturePage(
        val id: String,
        val sourceUri: String,
        val detectedQuad: DocumentQuad = DocumentQuad.DEFAULT_MARGIN,
        val editImmediately: Boolean = true
    ) : ScanEvent

    data class SelectPage(val index: Int) : ScanEvent
    data class UpdateQuad(val quad: DocumentQuad) : ScanEvent
    data object RotatePageRight : ScanEvent
    data class ApplyFilter(val filter: FilterPreset) : ScanEvent
    data class AdjustTone(val brightness: Int, val contrast: Int) : ScanEvent
    data object ConfirmCropToEnhance : ScanEvent
    data object ConfirmPageToReview : ScanEvent
    data object AddMorePages : ScanEvent
    data class ReorderPage(val fromIndex: Int, val toIndex: Int) : ScanEvent
    data class DeletePage(val index: Int) : ScanEvent
    data object BeginExport : ScanEvent
    data class FinishExport(val receipt: ExportReceipt) : ScanEvent
    data class FailExport(val message: String) : ScanEvent
    data object CancelError : ScanEvent
    data object DiscardSession : ScanEvent
}

/**
 * Pure-Kotlin state reducer for multi-page document capture, quad crop,
 * enhancement, reordering, and PDF export.
 */
object ScanSessionReducer {

    fun reduce(state: ScanSessionState, event: ScanEvent): Result<ScanSessionState> {
        return when (event) {
            is ScanEvent.StartSession -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot start session while exporting"))
                }
                Result.success(
                    ScanSessionState(
                        status = ScanStatus.CAPTURING,
                        pages = state.pages,
                        activePageIndex = if (state.pages.isEmpty()) -1 else state.activePageIndex.coerceIn(state.pages.indices),
                        lastExport = state.lastExport,
                        errorMessage = null
                    )
                )
            }

            is ScanEvent.CapturePage -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot capture while exporting"))
                }
                if (event.id.isBlank() || event.sourceUri.isBlank()) {
                    return Result.failure(IllegalArgumentException("Page id and URI must not be blank"))
                }
                if (state.pages.any { it.id == event.id }) {
                    return Result.failure(IllegalArgumentException("Duplicate page id: ${event.id}"))
                }
                val safeQuad = QuadGeometry.clampQuad(event.detectedQuad)
                    ?.takeIf { QuadGeometry.isValidQuad(it) }
                    ?: DocumentQuad.DEFAULT_MARGIN

                val updatedPages = state.pages + ScanPage(
                    id = event.id,
                    sourceUri = event.sourceUri,
                    quad = safeQuad
                )
                val nextStatus = if (event.editImmediately) ScanStatus.CROPPING else ScanStatus.CAPTURING
                Result.success(
                    state.copy(
                        status = nextStatus,
                        pages = updatedPages,
                        activePageIndex = updatedPages.lastIndex,
                        errorMessage = null
                    )
                )
            }

            is ScanEvent.SelectPage -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot switch page while exporting"))
                }
                if (event.index !in state.pages.indices) {
                    return Result.failure(IndexOutOfBoundsException("Page index ${event.index} out of bounds"))
                }
                Result.success(
                    state.copy(
                        activePageIndex = event.index,
                        status = if (state.status == ScanStatus.REVIEWING) ScanStatus.CROPPING else state.status,
                        errorMessage = null
                    )
                )
            }

            is ScanEvent.UpdateQuad -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot update quad while exporting"))
                }
                val idx = state.activePageIndex
                if (idx !in state.pages.indices) {
                    return Result.failure(IllegalStateException("No active page selected"))
                }
                val clamped = QuadGeometry.clampQuad(event.quad)
                    ?: return Result.failure(IllegalArgumentException("Quad contains non-finite coordinates"))
                if (!QuadGeometry.isValidQuad(clamped)) {
                    return Result.failure(IllegalArgumentException("Quad must be convex with area >= ${QuadGeometry.MIN_VALID_AREA}"))
                }
                val updated = state.pages.toMutableList()
                updated[idx] = updated[idx].copy(quad = clamped)
                Result.success(state.copy(pages = updated, errorMessage = null))
            }

            is ScanEvent.RotatePageRight -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot rotate while exporting"))
                }
                val idx = state.activePageIndex
                if (idx !in state.pages.indices) {
                    return Result.failure(IllegalStateException("No active page selected"))
                }
                val updated = state.pages.toMutableList()
                val cur = updated[idx]
                updated[idx] = cur.copy(rotationSteps = (cur.rotationSteps + 1) % 4)
                Result.success(state.copy(pages = updated, errorMessage = null))
            }

            is ScanEvent.ApplyFilter -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot change filter while exporting"))
                }
                val idx = state.activePageIndex
                if (idx !in state.pages.indices) {
                    return Result.failure(IllegalStateException("No active page selected"))
                }
                val updated = state.pages.toMutableList()
                updated[idx] = updated[idx].copy(filter = event.filter)
                Result.success(state.copy(pages = updated, errorMessage = null))
            }

            is ScanEvent.AdjustTone -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot adjust tone while exporting"))
                }
                if (event.brightness !in -50..50 || event.contrast !in 50..150) {
                    return Result.failure(IllegalArgumentException("Brightness [-50..50] or contrast [50..150] out of range"))
                }
                val idx = state.activePageIndex
                if (idx !in state.pages.indices) {
                    return Result.failure(IllegalStateException("No active page selected"))
                }
                val updated = state.pages.toMutableList()
                updated[idx] = updated[idx].copy(brightness = event.brightness, contrast = event.contrast)
                Result.success(state.copy(pages = updated, errorMessage = null))
            }

            is ScanEvent.ConfirmCropToEnhance -> {
                if (state.activePageIndex !in state.pages.indices) {
                    return Result.failure(IllegalStateException("No active page to enhance"))
                }
                Result.success(state.copy(status = ScanStatus.ENHANCING, errorMessage = null))
            }

            is ScanEvent.ConfirmPageToReview -> {
                if (state.pages.isEmpty()) {
                    return Result.failure(IllegalStateException("Cannot review empty scan queue"))
                }
                Result.success(state.copy(status = ScanStatus.REVIEWING, errorMessage = null))
            }

            is ScanEvent.AddMorePages -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot add pages while exporting"))
                }
                Result.success(state.copy(status = ScanStatus.CAPTURING, errorMessage = null))
            }

            is ScanEvent.ReorderPage -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot reorder while exporting"))
                }
                if (event.fromIndex !in state.pages.indices || event.toIndex !in state.pages.indices) {
                    return Result.failure(IndexOutOfBoundsException("Reorder index out of bounds"))
                }
                if (event.fromIndex == event.toIndex) {
                    return Result.success(state)
                }
                val updated = state.pages.toMutableList()
                val item = updated.removeAt(event.fromIndex)
                updated.add(event.toIndex, item)
                val newActive = when (state.activePageIndex) {
                    event.fromIndex -> event.toIndex
                    else -> updated.indexOfFirst { it.id == state.pages[state.activePageIndex].id }
                }
                Result.success(state.copy(pages = updated, activePageIndex = newActive, errorMessage = null))
            }

            is ScanEvent.DeletePage -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot delete while exporting"))
                }
                if (event.index !in state.pages.indices) {
                    return Result.failure(IndexOutOfBoundsException("Delete index out of bounds"))
                }
                val updated = state.pages.toMutableList()
                updated.removeAt(event.index)
                val nextIndex = if (updated.isEmpty()) {
                    -1
                } else {
                    state.activePageIndex.coerceAtMost(updated.lastIndex).coerceAtLeast(0)
                }
                val nextStatus = if (updated.isEmpty()) ScanStatus.CAPTURING else state.status
                Result.success(
                    state.copy(
                        status = nextStatus,
                        pages = updated,
                        activePageIndex = nextIndex,
                        errorMessage = null
                    )
                )
            }

            is ScanEvent.BeginExport -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Export already in progress"))
                }
                if (state.pages.isEmpty()) {
                    return Result.failure(IllegalStateException("Cannot export an empty scan session"))
                }
                Result.success(state.copy(status = ScanStatus.EXPORTING, errorMessage = null))
            }

            is ScanEvent.FinishExport -> {
                if (state.status != ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("FinishExport requires EXPORTING status"))
                }
                if (event.receipt.pageCount != state.pages.size) {
                    return Result.failure(IllegalArgumentException("Receipt pageCount does not match exported pages"))
                }
                Result.success(
                    ScanSessionState(
                        status = ScanStatus.IDLE,
                        pages = emptyList(),
                        activePageIndex = -1,
                        lastExport = event.receipt,
                        errorMessage = null
                    )
                )
            }

            is ScanEvent.FailExport -> {
                if (state.status != ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("FailExport requires EXPORTING status"))
                }
                Result.success(
                    state.copy(
                        status = ScanStatus.ERROR,
                        errorMessage = event.message.ifBlank { "Export failed" }
                    )
                )
            }

            is ScanEvent.CancelError -> {
                if (state.status != ScanStatus.ERROR) {
                    return Result.failure(IllegalStateException("CancelError requires ERROR status"))
                }
                val fallbackStatus = if (state.pages.isEmpty()) ScanStatus.CAPTURING else ScanStatus.REVIEWING
                Result.success(state.copy(status = fallbackStatus, errorMessage = null))
            }

            is ScanEvent.DiscardSession -> {
                if (state.status == ScanStatus.EXPORTING) {
                    return Result.failure(IllegalStateException("Cannot discard while exporting"))
                }
                Result.success(
                    ScanSessionState(
                        status = ScanStatus.IDLE,
                        pages = emptyList(),
                        activePageIndex = -1,
                        lastExport = state.lastExport,
                        errorMessage = null
                    )
                )
            }
        }
    }
}
