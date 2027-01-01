package lab.idrive.feature.rhmi.id5

/**
 * Wire targets that accept IMAGEDATA / JPEG via [rhmi_setData].
 * SOURCE-CODE-FACT: [imageIdModel] (e.g. 443, 465–475) must use imageId only — not listed here.
 */
sealed class Id5RaImageSlot(
    val modelId: Int,
    /** UI component id from DESCRIPTION; null = shell-managed slot (no setProperty). */
    val componentId: Int?,
    val layoutWidth: Int,
    val layoutHeight: Int,
    val hmiStateId: Int,
) {
    val requiresLayoutProperties: Boolean get() = componentId != null && layoutWidth > 0 && layoutHeight > 0

    /** State 24 cover — [ui_description.xml] `coverImageModel="456"` (no separate `<image>` component). */
    data object CoverState24 : Id5RaImageSlot(
        modelId = 456,
        componentId = null,
        layoutWidth = -1,
        layoutHeight = -1,
        hmiStateId = 24,
    )

    /** State 10 — `<image id="27" model="441">`, properties 320×320. */
    data object Image441State10 : Id5RaImageSlot(441, 27, 320, 320, 10)

    /** State 10 — `<image id="38" model="453">`, 200×200. */
    data object Image453State10 : Id5RaImageSlot(453, 38, 200, 200, 10)

    /** State 12 — `<image id="71" model="528">`, 180×180. */
    data object Image528State12 : Id5RaImageSlot(528, 71, 180, 180, 12)

    /** State 23 — `<image id="137" model="615">`, 240×110. */
    data object Image615State23 : Id5RaImageSlot(615, 137, 240, 110, 23)

    companion object {
        val fullscreenChoices: List<Id5RaImageSlot>
            get() = listOf(
                CoverState24,
                Image441State10,
                Image453State10,
                Image528State12,
                Image615State23,
            )

        fun fromModelId(modelId: Int): Id5RaImageSlot? = when (modelId) {
            CoverState24.modelId -> CoverState24
            Image441State10.modelId -> Image441State10
            Image453State10.modelId -> Image453State10
            Image528State12.modelId -> Image528State12
            Image615State23.modelId -> Image615State23
            else -> null
        }
    }
}