package com.hallow.calculator.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// a page laid out at full length and shifted up (Paparazzi scales very tall images down, so this keeps them sharp)
fun Modifier.fillMaxSizeCompat() = this.fillMaxSize()
fun Modifier.wrapTop() = this.wrapContentHeight(Alignment.Top, unbounded = true).requiredHeight(4000.dp)
fun Modifier.offsetUp(dp: Int) = this.offset(y = (-dp).dp)
