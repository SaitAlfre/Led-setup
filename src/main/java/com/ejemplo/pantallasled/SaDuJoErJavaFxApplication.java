package com.ejemplo.pantallasled;

import atlantafx.base.theme.PrimerDark;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Objects;

public class SaDuJoErJavaFxApplication extends Application {

    private ConfigurableApplicationContext context;

    @Override
    public void init() {
        this.context = new SpringApplicationBuilder(SaDuJoErLedSetupApplication.class)
                .web(WebApplicationType.NONE)
                .run(getParameters().getRaw().toArray(String[]::new));
    }

    @Override
    public void start(Stage saDuJoErStage) throws Exception {
        Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());

        context.getBean(com.ejemplo.pantallasled.ui.SaDuJoErAbridorArchivos.class).saDuJoErSetHostServices(getHostServices());

        FXMLLoader saDuJoErLoader = new FXMLLoader(getClass().getResource("/view/inicio-view.fxml"));
        // LINEA CLAVE: Spring entrega los controladores ya inyectados
        saDuJoErLoader.setControllerFactory(context::getBean);
        saDuJoErLoader.setClassLoader(getClass().getClassLoader());

        Scene saDuJoErScene = new Scene(saDuJoErLoader.load());
        saDuJoErScene.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/app.css")).toExternalForm());

        saDuJoErStage.setTitle("LED Setup");
        saDuJoErStage.getIcons().add(new Image(Objects.requireNonNull(
                getClass().getResourceAsStream("/icono.png"))));
        saDuJoErStage.setScene(saDuJoErScene);
        saDuJoErStage.setMinWidth(1150);
        saDuJoErStage.setMinHeight(720);
        saDuJoErStage.show();
    }

    @Override
    public void stop() {
        context.close();
        Platform.exit();
    }
}
