package com.zef.dndapp.ui.theme.navigation

object Routes {

    const val HOME = "home"
    const val MODE_SELECT = "mode_select"

    const val MASTER = "master"
    const val PLAYER = "player/{playerId}"

    fun player(playerId: String) = "player/$playerId"

    const val VALUE_LIST = "value_list"
    const val VALUE_EDITOR = "value_editor/{defId}"

    fun valueEditor(defId: String) = "value_editor/$defId"

    const val NODE_EDITOR = "node_editor"
    const val DNDSCRIPT_EDITOR = "dndscript_editor"

    const val SHEET_VIEWER = "sheet_viewer/{defId}/{playerId}"

    fun sheetViewer(defId: String, playerId: String) = "sheet_viewer/$defId/$playerId"

    const val CHARACTER_LIST = "character_list"

    const val CHARACTER_CREATE = "character_create/{defId}"

    fun characterCreate(defId: String) = "character_create/$defId"

    const val CHARACTER_CANVAS = "character_canvas/{playerId}"

    fun characterCanvas(playerId: String) = "character_canvas/$playerId"
}
