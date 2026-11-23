package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.model.Proyecto;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.springframework.stereotype.Component;

/**
 * Estado compartido entre vistas. Los controladores no se conocen entre si:
 * escuchan estas propiedades (por ejemplo, "Mis proyectos" pide abrir un proyecto en el disenador).
 */
@Component
public class EstadoSesion {

    /** Proyecto que se debe abrir en el disenador. */
    private final ObjectProperty<Proyecto> abrir = new SimpleObjectProperty<>();
    /** Sube cada vez que cambia el catalogo (para recargar los combos). */
    private final IntegerProperty versionCatalogo = new SimpleIntegerProperty();
    /** Sube cada vez que se guarda o borra un proyecto (para recargar la lista). */
    private final IntegerProperty versionProyectos = new SimpleIntegerProperty();

    /** Proyecto y resultado que se ven ahora en el diseñador (los usa la prueba de fallas). */
    private final ObjectProperty<Proyecto> proyectoActual = new SimpleObjectProperty<>();
    private final ObjectProperty<ResultadoPantalla> resultadoActual = new SimpleObjectProperty<>();

    /** Ultima lectura de la tarjeta Novastar (paso 1) o null si no se busco / se desconecto. */
    private final ObjectProperty<InfoTarjeta> tarjeta = new SimpleObjectProperty<>();

    public ObjectProperty<InfoTarjeta> tarjetaProperty() {
        return tarjeta;
    }

    public ObjectProperty<Proyecto> proyectoActualProperty() {
        return proyectoActual;
    }

    public ObjectProperty<ResultadoPantalla> resultadoActualProperty() {
        return resultadoActual;
    }

    public ObjectProperty<Proyecto> abrirProperty() {
        return abrir;
    }

    public void abrir(Proyecto p) {
        abrir.set(null);
        abrir.set(p);
    }

    public IntegerProperty versionCatalogoProperty() {
        return versionCatalogo;
    }

    public void catalogoCambio() {
        versionCatalogo.set(versionCatalogo.get() + 1);
    }

    /**
     * Pantalla que se va a setear en «Setear a mano»: el rango que escribe el usuario o, si lo pide desde
     * Modo completo, el proyecto abierto en el diseñador. Es lo único que mira el seteo directo.
     */
    private final ObjectProperty<ResultadoPantalla> resultadoSeteo = new SimpleObjectProperty<>();
    /** De dónde viene {@link #resultadoSeteo}: null = el rango; si no, el nombre del proyecto. */
    private final javafx.beans.property.StringProperty origenSeteo = new javafx.beans.property.SimpleStringProperty();
    /** Sección que se pide mostrar en la ventana principal ("conectar", "foto" o "rango"). */
    private final javafx.beans.property.StringProperty seccion = new javafx.beans.property.SimpleStringProperty();

    public ObjectProperty<ResultadoPantalla> resultadoSeteoProperty() {
        return resultadoSeteo;
    }

    public javafx.beans.property.StringProperty origenSeteoProperty() {
        return origenSeteo;
    }

    public javafx.beans.property.StringProperty seccionProperty() {
        return seccion;
    }

    /** Pide a la ventana principal mostrar una sección (aunque ya fuera la misma). */
    public void irA(String nombre) {
        seccion.set(null);
        seccion.set(nombre);
    }

    /** true mientras «Setear a mano» dejó un mapa en la RAM de la tarjeta que todavía no se guardó. */
    private final javafx.beans.property.BooleanProperty ramSinGuardar = new javafx.beans.property.SimpleBooleanProperty();

    public javafx.beans.property.BooleanProperty ramSinGuardarProperty() {
        return ramSinGuardar;
    }

    public IntegerProperty versionProyectosProperty() {
        return versionProyectos;
    }

    public void proyectosCambio() {
        versionProyectos.set(versionProyectos.get() + 1);
    }
}
