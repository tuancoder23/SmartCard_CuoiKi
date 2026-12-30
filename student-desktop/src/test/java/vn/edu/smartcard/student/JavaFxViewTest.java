package vn.edu.smartcard.student;

import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.testfx.framework.junit5.ApplicationTest;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.*;
import vn.edu.smartcard.student.api.BackendApi;
import vn.edu.smartcard.student.config.StudentConfig;
import vn.edu.smartcard.student.controller.MainController;
import vn.edu.smartcard.student.service.StudentCoordinator;
import vn.edu.smartcard.student.session.SessionManager;
import vn.edu.smartcard.student.smartcard.CardConnectionManager;
import java.time.Clock;

/** ScrollPane content needs a CSS skin before scene-graph lookup. Loads the real FXML/CSS on the native JavaFX event thread. No service harness is UI E2E. */
class JavaFxViewTest extends ApplicationTest {
 @Test void approvedAndReturnRequestsHaveNoSecondPinActionButBorrowedEquipmentCanRequestReturn(){interact(()->{try{
  FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));root=loader.load();stage.getScene().setRoot(root);root.applyCss();MainController controller=loader.getController();
  var state=MainController.class.getDeclaredField("last");state.setAccessible(true);state.set(controller,new SessionManager.Snapshot(0,SessionManager.Phase.AUTHENTICATED,null,null,null,false,"",null));
  var section=MainController.class.getDeclaredField("section");section.setAccessible(true);var actions=MainController.class.getDeclaredMethod("actions");actions.setAccessible(true);
  @SuppressWarnings("unchecked") TableView<vn.edu.smartcard.student.viewmodel.DisplayRow> table=(TableView<vn.edu.smartcard.student.viewmodel.DisplayRow>)root.lookup("#dataTable");
  var now=java.time.Instant.now();var equipment=new vn.edu.smartcard.student.dto.ApiDtos.Equipment("e","EQ1","cat","Device","","serial",java.math.BigDecimal.TEN,"GOOD","BORROWED");
  var request=new vn.edu.smartcard.student.dto.ApiDtos.Request("r","s","c","e","Lab",now,now.plusSeconds(86400),"APPROVED",now.plusSeconds(3600),null);
  section.set(controller,"requests");table.getItems().setAll(vn.edu.smartcard.student.viewmodel.DisplayRow.request(new vn.edu.smartcard.student.dto.ApiDtos.RequestRow(request,equipment,"Lab",now,null)));table.getSelectionModel().select(0);actions.invoke(controller);assertFalse(root.lookup("#primaryAction").isVisible());
  var borrow=new vn.edu.smartcard.student.dto.ApiDtos.Borrow("b","r","s","e",now,now.plusSeconds(86400),null,"GOOD",null,"BORROWED");var returned=new vn.edu.smartcard.student.dto.ApiDtos.Return("ret","b","PENDING",now,null,null,false,null);
  section.set(controller,"returns");table.getItems().setAll(vn.edu.smartcard.student.viewmodel.DisplayRow.returned(new vn.edu.smartcard.student.dto.ApiDtos.ReturnRow(returned,borrow,equipment,"Lab",null)));table.getSelectionModel().select(0);actions.invoke(controller);assertFalse(root.lookup("#primaryAction").isVisible());
  section.set(controller,"borrows");table.getItems().setAll(vn.edu.smartcard.student.viewmodel.DisplayRow.borrow(new vn.edu.smartcard.student.dto.ApiDtos.BorrowRow(borrow,equipment,"Lab",null,null,java.util.List.of())));table.getSelectionModel().select(0);actions.invoke(controller);assertTrue(root.lookup("#primaryAction").isVisible());assertFalse(root.lookup("#primaryAction").isDisabled());
 }catch(Exception e){throw new AssertionError(e);}});}
 @Test void changedRowUpdatesInPlaceAndPreservesOtherSelection(){interact(()->{try{
  FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));root=loader.load();stage.getScene().setRoot(root);root.applyCss();MainController controller=loader.getController();
  var apply=MainController.class.getDeclaredMethod("applyRows",java.util.List.class);apply.setAccessible(true);
  var first=new vn.edu.smartcard.student.viewmodel.DisplayRow("a","a",java.util.List.of("Available"));var second=new vn.edu.smartcard.student.viewmodel.DisplayRow("b","b",java.util.List.of("Selected"));apply.invoke(controller,java.util.List.of(first,second));
  @SuppressWarnings("unchecked") TableView<vn.edu.smartcard.student.viewmodel.DisplayRow> table=(TableView<vn.edu.smartcard.student.viewmodel.DisplayRow>)root.lookup("#dataTable");table.getSelectionModel().select(1);
  var changed=new vn.edu.smartcard.student.viewmodel.DisplayRow("a","updated",java.util.List.of("Borrowed"));apply.invoke(controller,java.util.List.of(changed,new vn.edu.smartcard.student.viewmodel.DisplayRow("b","b",java.util.List.of("Selected"))));
  assertSame(changed,table.getItems().get(0));assertSame(second,table.getItems().get(1));assertSame(second,table.getSelectionModel().getSelectedItem());
 }catch(Exception e){throw new AssertionError(e);}});}
 @Test void unchangedRowsDoNotEmitReplacementOrLoseSelection(){interact(()->{try{
  FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));root=loader.load();stage.getScene().setRoot(root);root.applyCss();MainController controller=loader.getController();
  var apply=MainController.class.getDeclaredMethod("applyRows",java.util.List.class);apply.setAccessible(true);
  var first=new vn.edu.smartcard.student.viewmodel.DisplayRow("row","value",java.util.List.of("Device","Available"));
  apply.invoke(controller,java.util.List.of(first));
  @SuppressWarnings("unchecked") TableView<vn.edu.smartcard.student.viewmodel.DisplayRow> table=(TableView<vn.edu.smartcard.student.viewmodel.DisplayRow>)root.lookup("#dataTable");
  table.getSelectionModel().select(0);var changes=new java.util.concurrent.atomic.AtomicInteger();
  table.getItems().addListener((javafx.collections.ListChangeListener<vn.edu.smartcard.student.viewmodel.DisplayRow>)c->changes.incrementAndGet());
  apply.invoke(controller,java.util.List.of(new vn.edu.smartcard.student.viewmodel.DisplayRow("row","value",java.util.List.of("Device","Available"))));
  assertEquals(0,changes.get(),"Unchanged polling response must not replace table rows");assertSame(first,table.getSelectionModel().getSelectedItem());
 }catch(Exception e){throw new AssertionError(e);}});}
 @Test void busyIndicatorReservesLayoutSpaceWhileIdle(){interact(()->{try{
  FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));Parent view=loader.load();stage.getScene().setRoot(view);view.applyCss();MainController controller=loader.getController();
  var render=MainController.class.getDeclaredMethod("render",SessionManager.Snapshot.class);render.setAccessible(true);render.invoke(controller,new SessionManager().snapshot());
  assertTrue(view.lookup("#busyIndicator").isManaged(),"Polling spinner must not shift the notice bar layout");assertFalse(view.lookup("#busyIndicator").isVisible());
 }catch(Exception e){throw new AssertionError(e);}});}
 @Test void unchangedReadersDoNotResetTheComboBox(){interact(()->{try{
  FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));Parent view=loader.load();stage.getScene().setRoot(view);view.applyCss();MainController controller=loader.getController();
  var update=MainController.class.getDeclaredMethod("updateReaders",java.util.List.class);update.setAccessible(true);
  var readers=java.util.List.of(new vn.edu.smartcard.student.smartcard.CardReaders.Reader("Test reader",true));update.invoke(controller,readers);
  ComboBox<?> combo=(ComboBox<?>)view.lookup("#readerCombo");var changes=new java.util.concurrent.atomic.AtomicInteger();combo.getItems().addListener((javafx.collections.ListChangeListener<Object>)c->changes.incrementAndGet());
  update.invoke(controller,readers);assertEquals(0,changes.get());assertEquals("Test reader",combo.getValue());
 }catch(Exception e){throw new AssertionError(e);}});}
 @Test void busyPageDisablesSearchAndFilters()throws Exception{
  var sessions=new SessionManager();sessions.busy(sessions.generation(),true);
  interact(()->{try{FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));Parent view=loader.load();stage.getScene().setRoot(view);view.applyCss();MainController controller=loader.getController();var render=MainController.class.getDeclaredMethod("render",SessionManager.Snapshot.class);render.setAccessible(true);render.invoke(controller,sessions.snapshot());for(String id:new String[]{"searchField","statusCombo","categoryCombo","previousButton","nextButton"})assertTrue(view.lookup("#"+id).isDisabled(),id);}catch(Exception e){throw new AssertionError(e);}});
 }
 private Parent root;private Stage stage;
 @Override public void start(Stage stage)throws Exception{this.stage=stage;root=FXMLLoader.load(getClass().getResource("/fxml/main.fxml"));Scene scene=new Scene(root,1200,850);scene.getStylesheets().add(getClass().getResource("/css/student.css").toExternalForm());stage.setScene(scene);stage.show();}
 @Test void realMainViewContainsPinOnlyAndAllNavigation(){interact(()->{assertNotNull(root.lookup("#loginPin"));assertInstanceOf(PasswordField.class,root.lookup("#loginPin"));assertNull(root.lookup("#username"));for(String id:new String[]{"navHome","navProfile","navEquipment","navRequests","navBorrows","navReturns","navHistory","navViolations","navChangePin","logoutButton"})assertNotNull(root.lookup("#"+id),id);});}
 @Test void dialogsLoadAndPinIsMasked(){interact(()->{try{Parent borrow=FXMLLoader.load(getClass().getResource("/fxml/borrow-dialog.fxml"));assertNotNull(borrow.lookup("#reasonField"));Parent signing=FXMLLoader.load(getClass().getResource("/fxml/transaction-dialog.fxml"));assertInstanceOf(PasswordField.class,signing.lookup("#transactionPin"));}catch(Exception e){throw new AssertionError(e);}});}
 @Test void delayedCardOperationDoesNotBlockFxAndLogoutClearsFields()throws Exception{
  var device=new TestDevice();device.issue();device.delayMillis=400;var cards=new CardConnectionManager(device);var sessions=new SessionManager();var config=StudentConfig.environment();var service=new StudentCoordinator(cards,new BackendApi(config),sessions,Clock.systemUTC(),config);
  try{interact(()->{try{FXMLLoader loader=new FXMLLoader(getClass().getResource("/fxml/main.fxml"));root=loader.load();MainController controller=loader.getController();stage.getScene().setRoot(root);root.applyCss();controller.configure(service);((PasswordField)root.lookup("#loginPin")).setText("123456");}catch(Exception e){throw new AssertionError(e);}});
   var slow=cards.connect("Test reader");CountDownLatch pulse=new CountDownLatch(1);javafx.application.Platform.runLater(pulse::countDown);assertTrue(pulse.await(500,TimeUnit.MILLISECONDS),"FX must respond while native I/O is waiting");slow.get(10,TimeUnit.SECONDS);service.logout();interact(()->{assertEquals("",((PasswordField)root.lookup("#loginPin")).getText());assertEquals("",((Label)root.lookup("#profileName")).getText());assertFalse(root.lookup("#sidebar").isVisible());});
  }finally{service.shutdown(java.time.Duration.ofSeconds(4));}
 }
}
