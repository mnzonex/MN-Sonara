package com.mnzonex.sonara.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.height(34.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "s",
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "sonara",
                modifier = Modifier.padding(start = 10.dp),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp
            )
        }

        Spacer(modifier = Modifier.height(56.dp))

        Text(
            text = "A softer place\nfor sound.",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 38.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-1.1).sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Your music, gathered in one quiet space.",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(56.dp))

        Text(
            text = "GET STARTED",
            color = MaterialTheme.colorScheme.primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.7.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Your library is waiting.",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Choose music on your device to begin listening. More discovery options will be added as source integrations are completed.",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
            fontSize = 14.sp,
            lineHeight = 21.sp
        )
    }
}
