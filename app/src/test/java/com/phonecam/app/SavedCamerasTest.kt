package com.phonecam.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedCamerasTest {
    private val door = SavedCamera("Portão", "192.168.0.10:5159", "111111", "Moto G")

    @Test
    fun survivesStorageEvenWithOddNames() {
        val list = listOf(door.copy(name = "Porta\tda\nfrente"), door.copy(address = "192.168.0.11:5159", device = ""))
        val back = SavedCameras.decode(SavedCameras.encode(list))
        assertEquals(listOf(list[0].copy(name = "Porta da frente"), list[1]), back)
        assertEquals(emptyList<SavedCamera>(), SavedCameras.decode(""))
    }

    @Test
    fun keepsOneEntryPerCameraAndTheChosenName() {
        var list = SavedCameras.remember(emptyList(), SavedCamera("", door.address, "111111", "Moto G"))
        list = SavedCameras.rename(list, door.address, "  Portão ")
        // Código novo no mesmo endereço, depois endereço novo com o mesmo código.
        list = SavedCameras.remember(list, SavedCamera("", door.address, "222222", ""))
        list = SavedCameras.remember(list, SavedCamera("", "192.168.0.20:5159", "222222", "Moto G"))
        assertEquals(listOf(SavedCamera("Portão", "192.168.0.20:5159", "222222", "Moto G")), list)

        // Outro aparelho igual, com outro código: é outra câmera, com nome próprio.
        list = SavedCameras.remember(list, SavedCamera("", "192.168.0.30:5159", "333333", "Moto G"))
        assertEquals(listOf("Portão", "Moto G"), list.map { it.name })
        assertEquals(listOf("Moto G"), SavedCameras.remove(list, "192.168.0.20:5159").map { it.name })
    }

    @Test
    fun takesTheTypedNameAndLimitsItsSize() {
        val long = "Portão da garagem lá dos fundos"
        var list = SavedCameras.remember(emptyList(), door.copy(name = "  Sala "))
        assertEquals("Sala", list.single().name)
        // Cadastrar de novo a mesma câmera com outro nome troca o nome.
        list = SavedCameras.remember(list, door.copy(name = long))
        assertEquals("Portão da garagem lá dos", list.single().name)
        // Repetido numa outra câmera: ganha número sem passar do limite.
        list = SavedCameras.remember(list, SavedCamera(long, "192.168.0.11:5159", "999999"))
        assertEquals("Portão da garagem lá 2", list[1].name)
        assertEquals(true, list.all { it.name.length <= SavedCameras.NAME_MAX })
        assertEquals(SavedCameras.NAME_MAX, SavedCameras.rename(list, door.address, "x".repeat(60))[0].name.length)
    }

    @Test
    fun followsACameraThatChangedAddress() {
        val moved = listOf(Found("Moto G", "192.168.0.55", 5159))
        fun locate(found: List<Found>, up: String) = SavedCameras.locate(door, listOf(door), { found }) { it == up }

        assertEquals(door.address, locate(moved, door.address))
        assertEquals("192.168.0.55:5159", locate(moved, "nenhum"))
        // Dois aparelhos iguais na rede: não dá para saber qual é.
        assertNull(locate(moved + Found("Moto G", "192.168.0.56", 5159), "nenhum"))
        assertNull(locate(listOf(Found("Outro", "192.168.0.55", 5159)), "nenhum"))
    }

    @Test
    fun keepsTheTurnOfEachLensWhereverTheCameraGoes() {
        var list = SavedCameras.setTurn(listOf(door), door.address, "Traseira", 90)
        list = SavedCameras.setTurn(list, door.address, "Frontal", 270)
        list = SavedCameras.decode(SavedCameras.encode(list))
        // Mudou o número na rede e o código: o giro vai junto.
        list = SavedCameras.remember(list, SavedCamera("", "192.168.0.99:5159", "222222", "Moto G"), door.address)
        assertEquals(90, SavedCameras.turn(list, "192.168.0.99:5159", "Traseira"))
        assertEquals(270, SavedCameras.turn(list, "192.168.0.99:5159", "Frontal"))
        assertNull(SavedCameras.turn(list, door.address, "Traseira"))
        // Lista gravada pela versão anterior continua abrindo.
        assertEquals(listOf(door), SavedCameras.decode("Portão\t192.168.0.10:5159\t111111\tMoto G"))
    }

    @Test
    fun completesTheTypedAddress() {
        assertEquals("192.168.0.10:5159", CameraLink.normalize(" http://192.168.0.10/ "))
        assertEquals("192.168.0.10:5160", CameraLink.normalize("192.168.0.10:5160"))
        assertEquals("", CameraLink.normalize("  "))
    }
}
