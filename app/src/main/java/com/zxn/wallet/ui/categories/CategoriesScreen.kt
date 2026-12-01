package com.zxn.wallet.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.common.label
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.ScreenHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    onOpen: (id: Long, type: TransactionType) -> Unit,
    onAdd: (TransactionType) -> Unit,
    vm: CategoriesViewModel = hiltViewModel(),
) {
    val all by vm.categories.collectAsStateWithLifecycle()
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    val tabs = listOf(TransactionType.EXPENSE, TransactionType.INCOME)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.categories_title), onBack)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
            tabs.forEachIndexed { i, t ->
                SegmentedButton(type == t, { type = t }, SegmentedButtonDefaults.itemShape(i, tabs.size)) { Text(t.label()) }
            }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(all.filter { it.type == type }, key = { it.id }) { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(c.id, c.type) }.padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    IconCircle(c.iconKey, Color(c.colorArgb), size = 40.dp)
                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        BlackButton(stringResource(R.string.category_add), { onAdd(type) }, Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
    }
}
