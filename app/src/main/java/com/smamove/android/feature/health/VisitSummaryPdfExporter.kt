package com.smamove.android.feature.health

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.smamove.android.core.network.dto.MedicalDocumentDto
import com.smamove.android.feature.careplan.CarePlanTask
import com.smamove.android.feature.records.DocumentNameFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports a clearly labelled, patient-generated Health & Progress summary PDF
 * to a user-selected Storage Access Framework URI.
 *
 * Explicitly distinguishes patient-reported observations from verified clinical measurements.
 */
object VisitSummaryPdfExporter {

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        patientName: String,
        dateRangeLabel: String,
        observations: List<HealthObservation>,
        careTasks: List<CarePlanTask>,
        moveTrackSessionsCompleted: Int,
        includeObservations: Boolean,
        includeCarePlan: Boolean,
        includeMoveTrack: Boolean,
        questionsToAsk: String = "",
        changesNoticed: String = "",
        personalNotes: String = "",
        selectedDocuments: List<MedicalDocumentDto> = emptyList(),
        includeQuestionsAndNotes: Boolean = true,
        includeSelectedDocuments: Boolean = true
    ): Result<Unit> {
        return try {
            val document = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas
            var y = 48f

            val titlePaint = Paint().apply {
                color = Color.rgb(49, 92, 101) // Deep Ocean #315C65
                textSize = 18f
                isFakeBoldText = true
            }
            val headerPaint = Paint().apply {
                color = Color.rgb(37, 143, 136) // Premium Teal #258F88
                textSize = 13f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(41, 58, 64) // Slate Ink #293A40
                textSize = 10.5f
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(94, 113, 118)
                textSize = 9.5f
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 48f) {
                    document.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = document.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun drawWrappedLine(text: String, paint: Paint, indent: Float = 40f, lineHeight: Float = 15f) {
                val maxChars = 78
                val words = text.split(" ")
                val current = StringBuilder()
                for (word in words) {
                    if (current.length + word.length + 1 > maxChars) {
                        ensureSpace(lineHeight)
                        canvas.drawText(current.toString(), indent, y, paint)
                        y += lineHeight
                        current.clear()
                    }
                    if (current.isNotEmpty()) current.append(" ")
                    current.append(word)
                }
                if (current.isNotEmpty()) {
                    ensureSpace(lineHeight)
                    canvas.drawText(current.toString(), indent, y, paint)
                    y += lineHeight
                }
            }

            canvas.drawText("SMA-Move — Patient-Generated Visit Summary", 40f, y, titlePaint)
            y += 20f
            val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
            canvas.drawText("Patient: $patientName  |  Range: $dateRangeLabel  |  Generated: $generatedAt", 40f, y, mutedPaint)
            y += 16f
            drawWrappedLine(
                "NOTICE: Self-reported observations below are patient-generated for discussion during a clinical visit. They are not verified clinical measurements or medical diagnoses.",
                mutedPaint
            )
            y += 12f

            if (includeCarePlan) {
                ensureSpace(36f)
                canvas.drawText("Care Plan Completion (App-Tracked Tasks)", 40f, y, headerPaint)
                y += 16f
                val completed = careTasks.count { it.isCompleted }
                canvas.drawText("Tasks completed: $completed of ${careTasks.size}", 40f, y, bodyPaint)
                y += 18f
            }

            if (includeMoveTrack) {
                ensureSpace(36f)
                canvas.drawText("MoveTrack Guided Sessions (App-Recorded)", 40f, y, headerPaint)
                y += 16f
                canvas.drawText("Completed MoveTrack sessions on record: $moveTrackSessionsCompleted", 40f, y, bodyPaint)
                y += 18f
            }

            if (includeObservations) {
                ensureSpace(36f)
                canvas.drawText("Patient-Reported Health Observations (${observations.size} entries)", 40f, y, headerPaint)
                y += 18f
                if (observations.isEmpty()) {
                    canvas.drawText("No self-reported observations recorded in this date range.", 40f, y, mutedPaint)
                    y += 16f
                } else {
                    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
                    observations.forEach { obs ->
                        ensureSpace(44f)
                        canvas.drawText("• ${fmt.format(Date(obs.timestamp))}", 40f, y, bodyPaint.apply { isFakeBoldText = true })
                        bodyPaint.isFakeBoldText = false
                        y += 14f
                        val tags = obs.summaryTags().joinToString(" | ") { "${it.first}: ${it.second}" }
                        if (tags.isNotBlank()) {
                            drawWrappedLine(tags, bodyPaint, indent = 52f)
                        }
                        if (obs.generalNotes.isNotBlank()) {
                            drawWrappedLine("Notes: ${obs.generalNotes}", mutedPaint, indent = 52f)
                        }
                        y += 6f
                    }
                }
            }

            if (includeQuestionsAndNotes &&
                (questionsToAsk.isNotBlank() || changesNoticed.isNotBlank() || personalNotes.isNotBlank())
            ) {
                ensureSpace(40f)
                canvas.drawText("User-Entered Visit Preparation Notes", 40f, y, headerPaint)
                y += 16f
                if (questionsToAsk.isNotBlank()) {
                    drawWrappedLine("Questions I want to ask: $questionsToAsk", bodyPaint)
                    y += 4f
                }
                if (changesNoticed.isNotBlank()) {
                    drawWrappedLine("Changes I have noticed: $changesNoticed", bodyPaint)
                    y += 4f
                }
                if (personalNotes.isNotBlank()) {
                    drawWrappedLine("Personal notes: $personalNotes", bodyPaint)
                    y += 4f
                }
                y += 10f
            }

            if (includeSelectedDocuments && selectedDocuments.isNotEmpty()) {
                ensureSpace(40f)
                canvas.drawText("Selected Medical Documents (${selectedDocuments.size})", 40f, y, headerPaint)
                y += 16f
                selectedDocuments.forEach { doc ->
                    val friendly = DocumentNameFormatter.formatDisplayName(
                        rawFileName = doc.fileName,
                        categoryLabel = doc.resolvedCategory.displayName,
                        dateHint = doc.documentDate ?: doc.uploadedAt
                    )
                    drawWrappedLine("• ${doc.title} ($friendly • ${doc.resolvedCategory.displayName})", bodyPaint)
                }
            }

            document.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                document.writeTo(out)
            } ?: throw IllegalStateException("Unable to open output stream for PDF.")
            document.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
