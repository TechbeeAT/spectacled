package at.techbee.spectacled.screens.details.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.NewLabel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.ai.AI_BATCH_CATEGORY_PREFIX
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.presentation.components.BottomSheetWithMenu
import at.techbee.spectacled.theme.AppTheme
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.add
import spectacled.shared.generated.resources.categories_show_all
import spectacled.shared.generated.resources.category
import spectacled.shared.generated.resources.create_category
import spectacled.shared.generated.resources.done
import spectacled.shared.generated.resources.search_add_category
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySelectionBottomSheet(
    allCategories: List<String>,
    selectedCategories: List<String>,
    onCategoryAdded: (String) -> Unit,
    onCategoryRemoved: (String) -> Unit,
    onDismiss: () -> Unit
) {

    var searchQuery by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var showAllCategories by remember { mutableStateOf(false) }
    val initialMaxCategories = 5

    val categoriesToShow by derivedStateOf {
        allCategories
            .asSequence()
            .filter { it !in IcalEntry.getSystemCatgories() }
            .filter { !it.startsWith(AI_BATCH_CATEGORY_PREFIX) }
            .filter { searchQuery.isBlank() || it.contains(searchQuery, true) }
            .sortedBy { it.uppercase() }
            .sortedBy { !selectedCategories.contains(it) }
            .toList()
    }

    fun onAddCategory() {
        onCategoryAdded(searchQuery)
        searchQuery = ""
        showAllCategories = false
    }


    LaunchedEffect(Unit) {
        delay(300.milliseconds)
        focusRequester.requestFocus()
    }

    BottomSheetWithMenu(
        onDismiss = { onDismiss() },
        headline = stringResource(Res.string.category),
        menuActionRight = {
            TextButton(
                onClick = {
                    if(searchQuery.isNotBlank())
                        onAddCategory()
                    else
                        onDismiss()
                },
            ) {
                if(searchQuery.isNotBlank())
                    Text(stringResource(Res.string.add))
                 else
                    Text(stringResource(Res.string.done))
            }
        },
    ) {

        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        ) {

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().animateContentSize()
            ) {
                categoriesToShow.forEachIndexed { index, category ->

                        if(!showAllCategories && index > initialMaxCategories-1)
                            return@forEachIndexed

                        FilterChip(
                            selected = selectedCategories.contains(category),
                            onClick = {
                                if (selectedCategories.contains(category))
                                    onCategoryRemoved(category)
                                else
                                    onCategoryAdded(category)
                            },
                            label = { Text(category) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, stringResource(Res.string.category)) }
                        )
                    }

                if(!showAllCategories && categoriesToShow.size >= initialMaxCategories)
                    TextButton(
                        onClick = { showAllCategories = true }
                    ) {
                        Text(stringResource(Res.string.categories_show_all, categoriesToShow.size))
                    }
            }

            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(Res.string.search_add_category)) },
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotBlank())
                                onAddCategory()
                            keyboardController?.hide()
                        },
                        enabled = searchQuery.isNotBlank(),
                        content = { Icon(Icons.Outlined.NewLabel, stringResource(Res.string.create_category)) }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (searchQuery.isNotBlank())
                            onAddCategory()
                    }
                ),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
        }
    }
}


@Preview
@Composable
private fun CategorySelectionBottomSheet_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            CategorySelectionBottomSheet(
                allCategories = listOf(AI_BATCH_CATEGORY_PREFIX + "test", "Category 5", "Category 1", "Category 2", "Category 3", "Category 4"),
                selectedCategories = listOf("Category 2"),
                onCategoryAdded = { },
                onCategoryRemoved = { },
                onDismiss = { }
            )
        }
    }
}

@Preview
@Composable
private fun CategorySelectionBottomSheet_3Categories_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            CategorySelectionBottomSheet(
                allCategories = listOf(AI_BATCH_CATEGORY_PREFIX + "test", "Category 5", "Category 1"),
                selectedCategories = listOf("Category 2"),
                onCategoryAdded = { },
                onCategoryRemoved = { },
                onDismiss = { }
            )
        }
    }
}
