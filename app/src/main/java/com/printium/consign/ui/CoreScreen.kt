package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.printium.consign.R
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CoreScreen(state: CoreState, retry: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.core_title), style=MaterialTheme.typography.headlineMedium,
                modifier=Modifier.semantics { heading() })
            Text(stringResource(R.string.core_stage), style=MaterialTheme.typography.bodyMedium)
            when (state) {
                CoreState.Loading -> Text(stringResource(R.string.core_loading))
                CoreState.Error -> {
                    Text(stringResource(R.string.core_error))
                    Button(onClick=retry,modifier=Modifier.heightIn(min=48.dp).testTag("retry")) {
                        Text(stringResource(R.string.core_retry))
                    }
                }
                is CoreState.Ready -> {
                    Text(stringResource(R.string.core_local), modifier=Modifier.semantics { heading() })
                    if(state.settlements==0) Text(stringResource(R.string.core_empty))
                    Text(stringResource(R.string.core_count,state.settlements))
                    val value=NumberFormat.getCurrencyInstance(Locale.US).format(BigDecimal.valueOf(state.dueCents,2))
                    Text(stringResource(R.string.core_due,value))
                }
            }
        }
    }
}
