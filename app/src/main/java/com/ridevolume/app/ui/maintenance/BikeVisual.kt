package com.ridevolume.app.ui.maintenance

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ridevolume.app.data.maintenance.MaintenanceBikeId

@Composable
fun BikePhoto(
    bike: MaintenanceBikeId,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resId = context.resources.getIdentifier(
        bike.drawableName,
        "drawable",
        context.packageName,
    )
    if (resId != 0) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = bike.displayName,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 240.dp),
            contentScale = ContentScale.Fit,
        )
    }
}
