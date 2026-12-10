// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import my.edu.taylors.ap.ui.screens.model.DiningTable;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.model.TableSession;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Money;
import my.edu.taylors.ap.ui.screens.util.TimeAgo;

/** Figma frame 15 – staff home: table tiles, takeaway queue; a tile opens the drawer (frame 16). */
public class StaffTablesController {

    private static final List<String> LEGEND = List.of("Free", "Seated", "In kitchen", "Unpaid", "Paid");
    private static final double TILE_MIN = 128;
    /** Every table tile has the same height, so a tile with more text can't stretch its row. */
    private static final double TILE_HEIGHT = 128;
    private static final double SIDE_BY_SIDE_MIN = 900;

    @FXML private VBox staffTablesRoot;
    @FXML private HBox topBar;
    @FXML private TopBarController topBarController;
    @FXML private StackPane staffStack;
    @FXML private VBox staffMenu;
    @FXML private StaffMenuController staffMenuController;
    @FXML private HBox staffStats;
    @FXML private ScrollPane staffScroll;
    @FXML private FlowPane tablesContent;
    @FXML private VBox tablesCard;
    @FXML private HBox legend;
    @FXML private FlowPane tablesGrid;
    @FXML private VBox takeawayCard;
    @FXML private Label queueCount;
    @FXML private VBox queueList;
    @FXML private Label queueEmpty;
    @FXML private HBox tableDrawer;
    @FXML private TableDrawerController tableDrawerController;

    private final AppState state = AppState.get();
    private Timeline ticker;
    private int ticks;

    @FXML
    private void initialize() {
        topBarController.showLogout(true);
        staffMenuController.setActive(Route.STAFF_TABLES);
        for (String status : LEGEND) {
            Label item = new Label(status);
            item.getStyleClass().addAll("legend-item", "lg-" + cssName(status));
            legend.getChildren().add(item);
        }
        refresh();
        state.addOrderListener(this::refresh);
        state.addCartListener(this::refresh);
        staffScroll.widthProperty().addListener((obs, o, n) -> relayout());

        // "just now" → "1 min ago" and the customer cancel countdown stay current.
        ticker = new Timeline(new KeyFrame(Duration.seconds(1), e -> tick()));
        ticker.setCycleCount(Animation.INDEFINITE);
        ticker.play();
        staffTablesRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                ticker.stop();
            }
        });
    }

    private void tick() {
        ticks++;
        Instant now = Instant.now();
        boolean countdown = StaffCards.anyCountdown(state.getSentOrders(), now);
        if (countdown || ticks % 30 == 0) {
            refresh();
        }
    }

    private void refresh() {
        state.refreshTables();
        Instant now = Instant.now();
        tablesGrid.getChildren().clear();
        for (DiningTable table : state.getTables()) {
            tablesGrid.getChildren().add(tableTile(table, now));
        }

        queueList.getChildren().clear();
        List<SentOrder> queue = new ArrayList<>();
        for (SentOrder o : state.getSentOrders()) {
            if (!o.dineIn() && !o.isCancelled() && !(o.isPaid() && o.status() == SentOrder.Status.READY)) {
                queue.add(o);
            }
        }
        for (SentOrder o : queue) {
            queueList.getChildren().add(StaffCards.orderCard(o, now));
        }
        queueCount.setText(String.valueOf(queue.size()));
        queueEmpty.setVisible(queue.isEmpty());
        queueEmpty.setManaged(queue.isEmpty());
        tableDrawerController.refresh();
        relayout();
    }

    /** Tile: number, status, seats or "3/4 pax · ⏱ just now", "1 order · Due RM8.00". */
    private Button tableTile(DiningTable table, Instant now) {
        int no = table.getNumber();
        String status = state.tableStatus(no);
        Label number = new Label(String.valueOf(no));
        number.getStyleClass().add("tile-number");
        Label statusLabel = new Label(status);
        statusLabel.getStyleClass().add("tile-status");
        VBox content = new VBox(number, statusLabel);
        content.getStyleClass().add("tile-content");
        content.setAlignment(Pos.TOP_LEFT);

        TableSession session = state.getSession(no).orElse(null);
        if (session == null) {
            content.getChildren().add(info("👥 " + table.getSeats() + " seats"));
            if (!table.isFree()) {
                content.getChildren().add(info("Open order from before"));
            }
        } else {
            content.getChildren().add(info("👥 " + session.pax() + "/" + table.getSeats() + " pax"));
            content.getChildren().add(info("⏱ " + TimeAgo.since(session.seatedAt(), now)));
            int orders = 0;
            for (SentOrder o : state.ordersForTable(no)) {
                if (!o.isCancelled()) {
                    orders++;
                }
            }
            long due = state.tableDueSen(no);
            if (orders > 0) {
                content.getChildren().add(info(orders + (orders == 1 ? " order" : " orders")
                        + (due > 0 ? " · Due " + Money.format(due) : " · Paid")));
            }
            int takeaways = state.takeawayAtTable(no).size();
            if (takeaways > 0) {
                content.getChildren().add(info("🥡 " + takeaways + " takeaway for this table"));
            }
        }

        Button tile = new Button();
        tile.setGraphic(content);
        tile.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        tile.getStyleClass().addAll("table-tile", "tile-" + cssName(status));
        tile.setMaxWidth(Double.MAX_VALUE);
        tile.setOnAction(e -> tableDrawerController.open(no));
        return tile;
    }

    private static Label info(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("tile-info");
        label.setWrapText(false);
        return label;
    }

    private static String cssName(String status) {
        return status.toLowerCase().replace(' ', '-');
    }

    /** Figma: tables 682 + queue 425 side by side; stacked when narrow. Tiles: 4 per row at full width. */
    private void relayout() {
        double width = staffScroll.getWidth() - 6;
        if (width <= 0) {
            return;
        }
        double gap = tablesContent.getHgap();
        boolean sideBySide = width >= SIDE_BY_SIDE_MIN;
        double tablesWidth = sideBySide ? Math.floor((width - gap) * 0.616) : width;
        double queueWidth = sideBySide ? Math.floor(width - gap - tablesWidth) : width;
        tablesCard.setPrefWidth(tablesWidth);
        tablesCard.setMaxWidth(tablesWidth);
        takeawayCard.setPrefWidth(queueWidth);
        takeawayCard.setMaxWidth(queueWidth);
        tablesContent.setPrefWrapLength(width);

        double inner = tablesWidth - 36;
        double tileGap = tablesGrid.getHgap();
        int columns = Math.max(2, Math.min(4, (int) ((inner + tileGap) / (TILE_MIN + tileGap))));
        double tileWidth = Math.floor((inner - tileGap * (columns - 1)) / columns);
        for (Node node : tablesGrid.getChildren()) {
            if (node instanceof Region tile) {
                tile.setPrefWidth(tileWidth);
                tile.setMaxWidth(tileWidth);
                tile.setMinHeight(TILE_HEIGHT);
                tile.setPrefHeight(TILE_HEIGHT);
                tile.setMaxHeight(TILE_HEIGHT);
            }
        }
        tablesGrid.setPrefWrapLength(inner);
    }
}
