package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.model.SaDuJoErProyecto;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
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
public class SaDuJoErEstadoSesion {

    /** Proyecto que se debe abrir en el disenador. */
    private final ObjectProperty<SaDuJoErProyecto> abrir = new SimpleObjectProperty<>();
    /** Sube cada vez que cambia el catalogo (para recargar los combos). */
    private final IntegerProperty versionCatalogo = new SimpleIntegerProperty();
    /** Sube cada vez que se guarda o borra un proyecto (para recargar la lista). */
    private final IntegerProperty versionProyectos = new SimpleIntegerProperty();

    /** Proyecto y resultado que se ven ahora en el diseñador (los usa la prueba de fallas). */
    private final ObjectProperty<SaDuJoErProyecto> proyectoActual = new SimpleObjectProperty<>();
    private final ObjectProperty<SaDuJoErResultadoPantalla> resultadoActual = new SimpleObjectProperty<>();

    /** Ultima lectura de la tarjeta Novastar (paso 1) o null si no se busco / se desconecto. */
    private final ObjectProperty<SaDuJoErInfoTarjeta> tarjeta = new SimpleObjectProperty<>();

    public ObjectProperty<SaDuJoErInfoTarjeta> saDuJoErTarjetaProperty() {
        return tarjeta;
    }

    public ObjectProperty<SaDuJoErProyecto> saDuJoErProyectoActualProperty() {
        return proyectoActual;
    }

    public ObjectProperty<SaDuJoErResultadoPantalla> saDuJoErResultadoActualProperty() {
        return resultadoActual;
    }

    public ObjectProperty<SaDuJoErProyecto> saDuJoErAbrirProperty() {
        return abrir;
    }

    public void saDuJoErAbrir(SaDuJoErProyecto saDuJoErP) {
        abrir.set(null);
        abrir.set(saDuJoErP);
    }

    public IntegerProperty saDuJoErVersionCatalogoProperty() {
        return versionCatalogo;
    }

    public void saDuJoErCatalogoCambio() {
        versionCatalogo.set(versionCatalogo.get() + 1);
    }

    /**
     * Pantalla que se va a setear en «Setear a mano»: el rango que escribe el usuario o, si lo pide desde
     * Modo completo, el proyecto abierto en el diseñador. Es lo único que mira el seteo directo.
     */
    private final ObjectProperty<SaDuJoErResultadoPantalla> resultadoSeteo = new SimpleObjectProperty<>();
    /** De dónde viene {@link #resultadoSeteo}: null = el rango; si no, el nombre del proyecto. */
    private final javafx.beans.property.StringProperty origenSeteo = new javafx.beans.property.SimpleStringProperty();
    /** Sección que se pide mostrar en la ventana principal ("conectar", "foto" o "rango"). */
    private final javafx.beans.property.StringProperty seccion = new javafx.beans.property.SimpleStringProperty();

    public ObjectProperty<SaDuJoErResultadoPantalla> saDuJoErResultadoSeteoProperty() {
        return resultadoSeteo;
    }

    public javafx.beans.property.StringProperty saDuJoErOrigenSeteoProperty() {
        return origenSeteo;
    }

    public javafx.beans.property.StringProperty saDuJoErSeccionProperty() {
        return seccion;
    }

    /** Pide a la ventana principal mostrar una sección (aunque ya fuera la misma). */
    public void saDuJoErIrA(String saDuJoErNombre) {
        seccion.set(null);
        seccion.set(saDuJoErNombre);
    }

    /** true mientras «Setear a mano» dejó un mapa en la RAM de la tarjeta que todavía no se guardó. */
    private final javafx.beans.property.BooleanProperty ramSinGuardar = new javafx.beans.property.SimpleBooleanProperty();

    public javafx.beans.property.BooleanProperty saDuJoErRamSinGuardarProperty() {
        return ramSinGuardar;
    }

    public IntegerProperty saDuJoErVersionProyectosProperty() {
        return versionProyectos;
    }

    public void saDuJoErProyectosCambio() {
        versionProyectos.set(versionProyectos.get() + 1);
    }
}
