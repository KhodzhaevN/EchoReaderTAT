package com.brahmadeo.supertonic.tts.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// EchoReaderTAT: one rounding scale for the whole app — chips and small fields 8, cards and list blocks 16,
// sheets and dialogs 24/28 (was 4/8/16/24/32: the smallest corners looked sharp next to the round dialogs)
val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
