/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.demo.ui.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import ch.srg.dataProvider.integrationlayer.request.parameters.Bu
import ch.srgssr.pillarbox.demo.ui.theme.PillarboxTheme
import ch.srgssr.pillarbox.demo.ui.theme.paddings

/**
 * Title of the Lists tab, like the iOS demo: it shows the selected business unit and server, for example "RTS (Production)", and opens a
 * menu to change them when clicked.
 *
 * @param bu The selected [Bu].
 * @param server The selected [ListsServer].
 * @param onBuSelected The action to perform when a [Bu] is selected.
 * @param onServerSelected The action to perform when a [ListsServer] is selected.
 * @param modifier The [Modifier] to apply to the title.
 */
@Composable
internal fun ListsTitle(
    bu: Bu,
    server: ListsServer,
    onBuSelected: (Bu) -> Unit,
    onServerSelected: (ListsServer) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuVisible by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier.clickable(
                onClickLabel = "Change business unit or server",
                role = Role.DropdownList,
            ) {
                isMenuVisible = true
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "${bu.name.uppercase()} (${server.label})")
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
            )
        }

        DropdownMenu(
            expanded = isMenuVisible,
            onDismissRequest = { isMenuVisible = false },
        ) {
            MenuHeader(text = "Business Unit")

            listsBus.forEach { item ->
                SelectableMenuItem(
                    text = item.name.uppercase(),
                    isSelected = item == bu,
                    onClick = {
                        onBuSelected(item)
                        isMenuVisible = false
                    },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = MaterialTheme.paddings.small))

            MenuHeader(text = "Server")

            ListsServer.entries.forEach { item ->
                SelectableMenuItem(
                    text = item.label,
                    isSelected = item == server,
                    onClick = {
                        onServerSelected(item)
                        isMenuVisible = false
                    },
                )
            }
        }
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .padding(MenuDefaults.DropdownMenuItemContentPadding)
            .padding(vertical = MaterialTheme.paddings.small)
            .semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun SelectableMenuItem(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = text) },
        onClick = onClick,
        modifier = Modifier.semantics { selected = isSelected },
        trailingIcon = if (isSelected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                )
            }
        } else {
            null
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun ListsTitlePreview() {
    PillarboxTheme {
        ListsTitle(
            bu = Bu.RTS,
            server = ListsServer.PRODUCTION,
            onBuSelected = {},
            onServerSelected = {},
        )
    }
}
