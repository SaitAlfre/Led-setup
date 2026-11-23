package com.ejemplo.pantallasled.novastar;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProtocoloNovastarTest {

    @Test
    void codificaLecturaComoElCodec() {
        byte[] t = PaqueteNovastar.codificar(1, Peticion.leerEmisora("modelo", 0, 0x2, 2), 0x2, 2, null);
        assertThat(t).hasSize(20);
        // cabecera 55 AA, ack 0, serie 1, origen FE, destino 0, tipo 0, puerto 0, receptora 0, io 0
        assertThat(t).startsWith((byte) 0x55, (byte) 0xAA, (byte) 0, (byte) 1, (byte) 0xFE, (byte) 0, (byte) 0, (byte) 0);
        assertThat(PaqueteNovastar.r32(t, 12)).isEqualTo(2);
        assertThat(PaqueteNovastar.r16(t, 16)).isEqualTo(2);
        // suma = 0x5555 + 1 + 0xFE + 2 + 2 = 0x5658, little endian
        assertThat(t[18]).isEqualTo((byte) 0x58);
        assertThat(t[19]).isEqualTo((byte) 0x56);
    }

    @Test
    void decodificadorJuntaTrozosIgnoraRuidoYDescartaSumaMala() {
        TarjetaSimulada t = new TarjetaSimulada(1);
        t.escribir(PaqueteNovastar.codificar(7, Peticion.leerEmisora("modelo", 0, 0x2, 2), 0x2, 2, null));
        byte[] buf = new byte[100];
        int n = t.leer(buf, 10);
        byte[] mala = buf.clone();
        mala[19] ^= 0x01;

        DecodificadorNovastar d = new DecodificadorNovastar();
        assertThat(d.agregar(new byte[]{0x13, (byte) 0xAA}, 2)).isEmpty();          // ruido + medio preambulo
        byte[] resto = new byte[n - 2];                                             // sin AA 55
        System.arraycopy(buf, 2, resto, 0, n - 2);
        assertThat(d.agregar(new byte[]{(byte) 0x55}, 1)).isEmpty();
        List<PaqueteNovastar> ok = d.agregar(resto, resto.length - 1);              // el preambulo ya llego partido
        // ultimo byte pendiente: todavia no esta completa
        assertThat(ok).isEmpty();
        ok = d.agregar(new byte[]{resto[resto.length - 1]}, 1);
        assertThat(ok).hasSize(1);
        assertThat(ok.get(0).serie).isEqualTo(7);
        assertThat(PaqueteNovastar.r16(ok.get(0).datos, 0)).isEqualTo(1);

        assertThat(new DecodificadorNovastar().agregar(mala, n)).isEmpty();
    }

    @Test
    void parteEscriturasLargasEnTrozosDe256() {
        List<byte[]> enviados = new ArrayList<>();
        TarjetaSimulada t = new TarjetaSimulada(1) {
            @Override
            public void escribir(byte[] trama) {
                enviados.add(trama);
                super.escribir(trama);
            }
        };
        ConexionNovastar c = new ConexionNovastar(t);
        c.enviar(Peticion.escribirEmisora("xy", 0, Direcciones.TABLA_XY, new byte[600]));
        assertThat(enviados).hasSize(3);
        assertThat(enviados).extracting(b -> PaqueteNovastar.r32(b, 12))
                .containsExactly(0x03000000L, 0x03000100L, 0x03000200L);
        assertThat(enviados).extracting(b -> PaqueteNovastar.r16(b, 16)).containsExactly(256, 256, 88);
    }

    @Test
    void posicionesXPrimeroYDespuesY() {
        TarjetaSimulada t = new TarjetaSimulada(2);
        SesionNovastar s = new SesionNovastar(new ConexionNovastar(t));
        s.escribirPosiciones(0, 0, new int[][]{{1152, 384}, {0, 128}});
        // bytes documentados en la prueba real: [128,4,128,1] = X 1152, Y 384
        assertThat(t.leer16("E", 0x03000000L)).isEqualTo(1152);
        assertThat(t.leer16("E", 0x03000002L)).isEqualTo(384);
        assertThat(t.leer16("E", 0x03000006L)).isEqualTo(128);
        assertThat(s.leerPosiciones(0, 0, 2)).isDeepEqualTo(new int[][]{{1152, 384}, {0, 128}});
        // puerto 2 empieza 0x1000 mas alla
        assertThat(Direcciones.posicionReceptora(1, 3)).isEqualTo(0x0300100CL);
    }

    @Test
    void direccionesDeAreaDePuerto() {
        assertThat(Direcciones.anchoPuerto(0)).isEqualTo(0x02000051L);
        assertThat(Direcciones.yPuerto(1)).isEqualTo(0x02000051L + 9 + 6);
        assertThat(Direcciones.areaPuerto(4)).isEqualTo(0x020000B1L);
        assertThat(Direcciones.areaPuerto(8)).isEqualTo(0x02000131L);
        assertThat(Direcciones.areaPuerto(16)).isEqualTo(0x02010041L);
    }

    @Test
    void guardadoDeEmisoraSinAcuseEsInciertoYNoSeRepite() {
        TarjetaSimulada t = new TarjetaSimulada(1);
        t.guardadoSinAcuse = true;
        SesionNovastar s = new SesionNovastar(new ConexionNovastar(t));
        long inicio = System.currentTimeMillis();
        boolean acuse = s.guardarEmisora(0, 300);
        assertThat(acuse).isFalse();
        assertThat(System.currentTimeMillis() - inicio).isGreaterThanOrEqualTo(290);
        assertThat(t.guardadosEmisora).isEqualTo(1);
    }

    @Test
    void leeNombreYModeloDeLaEmisora() {
        SesionNovastar s = new SesionNovastar(new ConexionNovastar(new TarjetaSimulada(1)));
        assertThat(s.modeloEmisora(0)).isEqualTo(1);
        assertThat(s.modeloEmisora(1)).isEqualTo(-1);
        assertThat(s.nombreEmisora(0)).isEqualTo("MCTRL300");
        assertThat(s.paqueteMaximo(0)).isEqualTo(256);
        assertThat(ModelosEmisora.buscar(1).puertos()).isEqualTo(2);
    }
}
