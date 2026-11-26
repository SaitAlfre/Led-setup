package com.ejemplo.pantallasled.novastar;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SaDuJoErProtocoloNovastarTest {

    @Test
    void saDuJoErCodificaLecturaComoElCodec() {
        byte[] saDuJoErT = SaDuJoErPaqueteNovastar.saDuJoErCodificar(1, SaDuJoErPeticion.saDuJoErLeerEmisora("modelo", 0, 0x2, 2), 0x2, 2, null);
        assertThat(saDuJoErT).hasSize(20);
        // cabecera 55 AA, ack 0, serie 1, origen FE, destino 0, tipo 0, puerto 0, receptora 0, io 0
        assertThat(saDuJoErT).startsWith((byte) 0x55, (byte) 0xAA, (byte) 0, (byte) 1, (byte) 0xFE, (byte) 0, (byte) 0, (byte) 0);
        assertThat(SaDuJoErPaqueteNovastar.saDuJoErR32(saDuJoErT, 12)).isEqualTo(2);
        assertThat(SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErT, 16)).isEqualTo(2);
        // suma = 0x5555 + 1 + 0xFE + 2 + 2 = 0x5658, little endian
        assertThat(saDuJoErT[18]).isEqualTo((byte) 0x58);
        assertThat(saDuJoErT[19]).isEqualTo((byte) 0x56);
    }

    @Test
    void saDuJoErDecodificadorJuntaTrozosIgnoraRuidoYDescartaSumaMala() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1);
        saDuJoErT.saDuJoErEscribir(SaDuJoErPaqueteNovastar.saDuJoErCodificar(7, SaDuJoErPeticion.saDuJoErLeerEmisora("modelo", 0, 0x2, 2), 0x2, 2, null));
        byte[] saDuJoErBuf = new byte[100];
        int saDuJoErN = saDuJoErT.saDuJoErLeer(saDuJoErBuf, 10);
        byte[] saDuJoErMala = saDuJoErBuf.clone();
        saDuJoErMala[19] ^= 0x01;

        SaDuJoErDecodificadorNovastar saDuJoErD = new SaDuJoErDecodificadorNovastar();
        assertThat(saDuJoErD.saDuJoErAgregar(new byte[]{0x13, (byte) 0xAA}, 2)).isEmpty();          // ruido + medio preambulo
        byte[] saDuJoErResto = new byte[saDuJoErN - 2];                                             // sin AA 55
        System.arraycopy(saDuJoErBuf, 2, saDuJoErResto, 0, saDuJoErN - 2);
        assertThat(saDuJoErD.saDuJoErAgregar(new byte[]{(byte) 0x55}, 1)).isEmpty();
        List<SaDuJoErPaqueteNovastar> saDuJoErOk = saDuJoErD.saDuJoErAgregar(saDuJoErResto, saDuJoErResto.length - 1);              // el preambulo ya llego partido
        // ultimo byte pendiente: todavia no esta completa
        assertThat(saDuJoErOk).isEmpty();
        saDuJoErOk = saDuJoErD.saDuJoErAgregar(new byte[]{saDuJoErResto[saDuJoErResto.length - 1]}, 1);
        assertThat(saDuJoErOk).hasSize(1);
        assertThat(saDuJoErOk.get(0).serie).isEqualTo(7);
        assertThat(SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErOk.get(0).datos, 0)).isEqualTo(1);

        assertThat(new SaDuJoErDecodificadorNovastar().saDuJoErAgregar(saDuJoErMala, saDuJoErN)).isEmpty();
    }

    @Test
    void saDuJoErParteEscriturasLargasEnTrozosDe256() {
        List<byte[]> saDuJoErEnviados = new ArrayList<>();
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1) {
            @Override
            public void saDuJoErEscribir(byte[] saDuJoErTrama) {
                saDuJoErEnviados.add(saDuJoErTrama);
                super.saDuJoErEscribir(saDuJoErTrama);
            }
        };
        SaDuJoErConexionNovastar saDuJoErC = new SaDuJoErConexionNovastar(saDuJoErT);
        saDuJoErC.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("xy", 0, SaDuJoErDirecciones.TABLA_XY, new byte[600]));
        assertThat(saDuJoErEnviados).hasSize(3);
        assertThat(saDuJoErEnviados).extracting(saDuJoErB -> SaDuJoErPaqueteNovastar.saDuJoErR32(saDuJoErB, 12))
                .containsExactly(0x03000000L, 0x03000100L, 0x03000200L);
        assertThat(saDuJoErEnviados).extracting(saDuJoErB -> SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErB, 16)).containsExactly(256, 256, 88);
    }

    @Test
    void saDuJoErPosicionesXPrimeroYDespuesY() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(2);
        SaDuJoErSesionNovastar saDuJoErS = new SaDuJoErSesionNovastar(new SaDuJoErConexionNovastar(saDuJoErT));
        saDuJoErS.saDuJoErEscribirPosiciones(0, 0, new int[][]{{1152, 384}, {0, 128}});
        // bytes documentados en la prueba real: [128,4,128,1] = X 1152, Y 384
        assertThat(saDuJoErT.saDuJoErLeer16("E", 0x03000000L)).isEqualTo(1152);
        assertThat(saDuJoErT.saDuJoErLeer16("E", 0x03000002L)).isEqualTo(384);
        assertThat(saDuJoErT.saDuJoErLeer16("E", 0x03000006L)).isEqualTo(128);
        assertThat(saDuJoErS.saDuJoErLeerPosiciones(0, 0, 2)).isDeepEqualTo(new int[][]{{1152, 384}, {0, 128}});
        // puerto 2 empieza 0x1000 mas alla
        assertThat(SaDuJoErDirecciones.saDuJoErPosicionReceptora(1, 3)).isEqualTo(0x0300100CL);
    }

    @Test
    void saDuJoErDireccionesDeAreaDePuerto() {
        assertThat(SaDuJoErDirecciones.saDuJoErAnchoPuerto(0)).isEqualTo(0x02000051L);
        assertThat(SaDuJoErDirecciones.saDuJoErYPuerto(1)).isEqualTo(0x02000051L + 9 + 6);
        assertThat(SaDuJoErDirecciones.saDuJoErAreaPuerto(4)).isEqualTo(0x020000B1L);
        assertThat(SaDuJoErDirecciones.saDuJoErAreaPuerto(8)).isEqualTo(0x02000131L);
        assertThat(SaDuJoErDirecciones.saDuJoErAreaPuerto(16)).isEqualTo(0x02010041L);
    }

    @Test
    void saDuJoErGuardadoDeEmisoraSinAcuseEsInciertoYNoSeRepite() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1);
        saDuJoErT.guardadoSinAcuse = true;
        SaDuJoErSesionNovastar saDuJoErS = new SaDuJoErSesionNovastar(new SaDuJoErConexionNovastar(saDuJoErT));
        long saDuJoErInicio = System.currentTimeMillis();
        boolean saDuJoErAcuse = saDuJoErS.saDuJoErGuardarEmisora(0, 300);
        assertThat(saDuJoErAcuse).isFalse();
        assertThat(System.currentTimeMillis() - saDuJoErInicio).isGreaterThanOrEqualTo(290);
        assertThat(saDuJoErT.guardadosEmisora).isEqualTo(1);
    }

    @Test
    void saDuJoErLeeNombreYModeloDeLaEmisora() {
        SaDuJoErSesionNovastar saDuJoErS = new SaDuJoErSesionNovastar(new SaDuJoErConexionNovastar(new SaDuJoErTarjetaSimulada(1)));
        assertThat(saDuJoErS.saDuJoErModeloEmisora(0)).isEqualTo(1);
        assertThat(saDuJoErS.saDuJoErModeloEmisora(1)).isEqualTo(-1);
        assertThat(saDuJoErS.saDuJoErNombreEmisora(0)).isEqualTo("MCTRL300");
        assertThat(saDuJoErS.saDuJoErPaqueteMaximo(0)).isEqualTo(256);
        assertThat(SaDuJoErModelosEmisora.saDuJoErBuscar(1).puertos()).isEqualTo(2);
    }
}
