package vn.edu.smartcard.student;

import javafx.application.*;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.*;
import javafx.scene.image.WritableImage;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.*;
import vn.edu.smartcard.student.api.BackendApi;
import vn.edu.smartcard.student.config.StudentConfig;
import vn.edu.smartcard.student.controller.MainController;
import vn.edu.smartcard.student.service.StudentCoordinator;
import vn.edu.smartcard.student.session.SessionManager;
import vn.edu.smartcard.student.smartcard.CardConnectionManager;
import vn.edu.smartcard.student.viewmodel.DisplayRow;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Drives controls of the REAL JavaFX UI. Test sources excluded from every production artifact.
 * No direct calls to login/sign/borrow/return services are exposed by this bridge. */
public final class StudentUiFixtureMain {
 public static void main(String[] args){if(!"true".equals(System.getenv("PHASE4_UI_TEST")))throw new IllegalStateException("Explicit test opt-in required");Application.launch(Ui.class,args);}
 public static final class Ui extends Application {
  private final ObjectMapper json=new ObjectMapper();private Stage stage;private Parent root;private MainController controller;private StudentCoordinator coordinator;private HttpServer server;private ExecutorService requests;private String secret;
  @Override public void start(Stage stage)throws Exception{
   this.stage=stage;boolean mainDemo="true".equals(System.getenv("SMARTCARD_MAIN_DEMO"));JsonNode fixture=json.readTree(Files.readString(mainDemo?Path.of(".tools","main-demo","runtime.json"):Path.of(".tools","phase4-fixture.json")));secret=fixture.path("testSecret").asText();if(secret.length()<40)throw new IllegalStateException("Missing test capability");
   if(mainDemo&&(!"MAIN_DB_NATIVE_PCSC".equals(fixture.path("mode").asText())||!"http://127.0.0.1:8080/api/v1".equals(fixture.path("backend").asText())))throw new IllegalStateException("Main demo requires explicit native PCSC/main Backend binding");
   var config=new StudentConfig(URI.create(fixture.path("backend").asText()),Duration.ofSeconds(mainDemo?60:10),Duration.ofMillis(150),Duration.ofSeconds(2));coordinator=new StudentCoordinator(new CardConnectionManager(mainDemo?new vn.edu.smartcard.student.smartcard.CardReaders.Pcsc():new RemoteTestReaders(secret)),new BackendApi(config),new SessionManager(),Clock.systemUTC(),config);
   FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));root=loader.load();controller=loader.getController();Scene scene=new Scene(root,1320,880);scene.getStylesheets().add(getClass().getResource("/css/student.css").toExternalForm());stage.setTitle(mainDemo?"Smart Card · Sinh viên · DEMO DATABASE CHÍNH / PCSC":"Smart Card · Sinh viên · TEST ONLY");stage.setScene(scene);stage.show();controller.configure(coordinator);
   server=HttpServer.create(new InetSocketAddress("127.0.0.1",18769),0);requests=Executors.newFixedThreadPool(2);server.setExecutor(requests);server.createContext("/ui",this::request);server.start();System.out.println("PHASE4 JAVA FX UI READY: real FXML controls and shared card transport");
  }
  private Node node(String id){if(!id.matches("[a-zA-Z][a-zA-Z0-9]{0,60}"))throw new IllegalArgumentException();List<Window> windows=new ArrayList<>(Window.getWindows());Collections.reverse(windows);for(Window w:windows){if(w.isShowing()&&w.getScene()!=null){Node found=w.getScene().getRoot().lookup("#"+id);if(found!=null&&found.isVisible())return found;}}throw new IllegalArgumentException("Missing control");}
  @SuppressWarnings("unchecked") private Object operation(JsonNode input)throws Exception{
   switch(input.path("operation").asText()){
    case "click" -> {ButtonBase button=(ButtonBase)node(input.path("id").asText());if(button.isDisabled())throw new IllegalStateException("Disabled control");button.fire();}
    case "clickAsync" -> {ButtonBase button=(ButtonBase)node(input.path("id").asText());if(button.isDisabled())throw new IllegalStateException("Disabled control");Platform.runLater(button::fire);}
    case "input" -> {Node control=node(input.path("id").asText());if(control instanceof TextInputControl field)field.setText(input.path("value").asText());else if(control instanceof DatePicker date)date.setValue(LocalDate.parse(input.path("value").asText()));else throw new IllegalArgumentException();}
    case "select" -> {TableView<DisplayRow> table=(TableView<DisplayRow>)node("dataTable");String contains=input.path("contains").asText();var row=table.getItems().stream().filter(r->java.util.stream.IntStream.range(0,6).anyMatch(i->r.cell(i).contains(contains))).findFirst().orElseThrow();table.getSelectionModel().select(row);}
    case "screenshot" -> {String name=input.path("name").asText();if(!name.matches("phase4-[a-z-]+"))throw new IllegalArgumentException();WritableImage fx=stage.getScene().snapshot(null);BufferedImage image=new BufferedImage((int)fx.getWidth(),(int)fx.getHeight(),BufferedImage.TYPE_INT_ARGB);for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)image.setRGB(x,y,fx.getPixelReader().getArgb(x,y));Path path="true".equals(System.getenv("SMARTCARD_MAIN_DEMO"))?Path.of(".tools","main-demo","screenshots",name+".png"):Path.of("docs","screenshots",name+".png");Files.createDirectories(path.getParent());ImageIO.write(image,"png",path.toFile());}
    case "state" -> {}
    default -> throw new IllegalArgumentException();
   }
   var snapshot=coordinator.sessions().snapshot();Map<String,Object> state=new LinkedHashMap<>();state.put("phase",snapshot.phase().name());state.put("busy",snapshot.busy());state.put("generation",snapshot.generation());state.put("message",((Label)root.lookup("#messageLabel")).getText());state.put("profileName",((Label)root.lookup("#profileName")).getText());state.put("profileCode",((Label)root.lookup("#profileCode")).getText());state.put("cardId",snapshot.card()==null?"":snapshot.card().cardId());state.put("photoVisible",((javafx.scene.image.ImageView)root.lookup("#profilePhoto")).getImage()!=null);
   var table=(TableView<DisplayRow>)root.lookup("#dataTable");state.put("rows",table.getItems().stream().map(r->Map.of("id",r.id(),"cells",java.util.stream.IntStream.range(0,6).mapToObj(r::cell).toList())).toList());state.put("windows",Window.getWindows().stream().filter(Window::isShowing).count());state.put("primaryEnabled",!root.lookup("#primaryAction").isDisabled());state.put("pinEmpty",((PasswordField)root.lookup("#loginPin")).getText().isEmpty());return state;
  }
  private void request(HttpExchange ex)throws java.io.IOException{try{
   if(!ex.getRemoteAddress().getAddress().isLoopbackAddress()||!"POST".equals(ex.getRequestMethod())||!"/ui".equals(ex.getRequestURI().getPath())||ex.getRequestHeaders().containsKey("Origin")||!"127.0.0.1:18769".equals(ex.getRequestHeaders().getFirst("Host"))||!MessageDigest.isEqual(secret.getBytes(StandardCharsets.US_ASCII),Optional.ofNullable(ex.getRequestHeaders().getFirst("X-Test-Secret")).orElse("").getBytes(StandardCharsets.US_ASCII))){ex.sendResponseHeaders(403,-1);return;}
   byte[] body=ex.getRequestBody().readNBytes(4097);if(body.length>4096){ex.sendResponseHeaders(413,-1);return;}JsonNode input;try{input=json.readTree(body);}finally{Arrays.fill(body,(byte)0);}FutureTask<Object> task=new FutureTask<>(()->operation(input));Platform.runLater(task);byte[] result=json.writeValueAsBytes(task.get(15,TimeUnit.SECONDS));ex.getResponseHeaders().set("Content-Type","application/json");ex.sendResponseHeaders(200,result.length);ex.getResponseBody().write(result);
  }catch(Exception e){ex.sendResponseHeaders(409,-1);}finally{ex.close();}}
  @Override public void stop(){if(server!=null)server.stop(0);if(requests!=null)requests.shutdownNow();if(controller!=null)controller.dispose();if(coordinator!=null)coordinator.close();}
 }
}
