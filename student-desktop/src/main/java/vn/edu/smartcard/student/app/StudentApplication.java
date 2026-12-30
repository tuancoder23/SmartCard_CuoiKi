package vn.edu.smartcard.student.app;
import javafx.application.*;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.stage.Stage;
import vn.edu.smartcard.student.api.BackendApi;
import vn.edu.smartcard.student.config.StudentConfig;
import vn.edu.smartcard.student.controller.MainController;
import vn.edu.smartcard.student.service.StudentCoordinator;
import vn.edu.smartcard.student.session.SessionManager;
import vn.edu.smartcard.student.smartcard.*;
import java.time.*;

public final class StudentApplication extends Application {
 private StudentCoordinator coordinator;private MainController controller;
 @Override public void start(Stage stage)throws Exception{
  StudentConfig config=StudentConfig.environment();coordinator=new StudentCoordinator(new CardConnectionManager(new CardReaders.Pcsc()),new BackendApi(config),new SessionManager(),Clock.systemUTC(),config);
  FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));Parent root=loader.load();controller=loader.getController();Scene scene=new Scene(root,1320,880);scene.getStylesheets().add(getClass().getResource("/css/student.css").toExternalForm());stage.setScene(scene);stage.setTitle("Smart Card · Sinh viên");stage.setMinWidth(1060);stage.setMinHeight(720);controller.configure(coordinator);stage.setOnCloseRequest(event->{event.consume();controller.dispose();stage.hide();Thread shutdown=new Thread(()->{coordinator.shutdown(Duration.ofSeconds(8));Platform.exit();},"student-shutdown");shutdown.start();});stage.show();
 }
 @Override public void stop(){if(controller!=null)controller.dispose();if(coordinator!=null)coordinator.close();}
}
