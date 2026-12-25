package com.a1573595.musicplayer.ui

import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTTypeAudio
import platform.darwin.NSObject

/**
 * The system's file picker for songs. The picker holds this weakly, so someone else has to keep it.
 *
 * @param onPicked receives temporary copies, which are the caller's to delete.
 */
internal class SongImporter(private val onPicked: (List<NSURL>) -> Unit) :
    NSObject(), UIDocumentPickerDelegateProtocol {
    fun open(screen: UIViewController) {
        if (screen.presentedViewController != null) return

        val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeAudio), asCopy = true)
        picker.allowsMultipleSelection = true
        picker.delegate = this
        screen.presentViewController(picker, animated = true, completion = null)
    }

    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) =
        onPicked(didPickDocumentsAtURLs.map { it as NSURL })
}
