package app.irmando

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.irmando.datos.Almacen
import app.irmando.ir.Emisor

/** Mosaico de ajustes rápidos: enciende/apaga el televisor actual sin abrir la app. */
class MosaicoEncender : TileService() {
    override fun onStartListening() {
        val a = Almacen(this)
        qsTile?.apply {
            state = if (a.encendidoActual != null) Tile.STATE_INACTIVE else Tile.STATE_UNAVAILABLE
            subtitle = a.nombreActual ?: "Sin TV configurada"
            updateTile()
        }
    }

    override fun onClick() {
        val s = Almacen(this).encendidoActual ?: return
        Emisor.de(this).enviar(s)
        qsTile?.apply { state = Tile.STATE_ACTIVE; updateTile() }
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }
}
