package microgrid;

import java.awt.Desktop;
import java.net.URI;
import java.nio.file.Path;

import microgrid.ai.AiApiHandler;
import microgrid.assistant.AssistantApiHandler;
import microgrid.auth.AuthService;
import microgrid.auth.PasswordHasher;
import microgrid.db.BuildingRepository;
import microgrid.db.BuildingTypeRepository;
import microgrid.db.Database;
import microgrid.db.DatabaseSeeder;
import microgrid.db.JdbcBuildingRepository;
import microgrid.db.JdbcBuildingTypeRepository;
import microgrid.db.JdbcNotificationRepository;
import microgrid.db.JdbcReadingRepository;
import microgrid.db.JdbcSessionRepository;
import microgrid.db.JdbcSettingsRepository;
import microgrid.db.JdbcUserRepository;
import microgrid.db.ReadingRepository;
import microgrid.db.SettingsRepository;
import microgrid.grid.Microgrid;
import microgrid.live.LiveApiHandler;
import microgrid.notify.GridAlertWatcher;
import microgrid.notify.NotificationService;
import microgrid.report.ReadingRecorder;
import microgrid.sim.SimulationApiHandler;
import microgrid.village.BuildingService;
import microgrid.village.MapLoader;
import microgrid.village.PlacementValidator;
import microgrid.village.VillageInfo;
import microgrid.village.VillageMap;
import microgrid.web.AuthController;
import microgrid.web.AuthFilter;
import microgrid.web.NotificationController;
import microgrid.web.ReportController;
import microgrid.web.Router;
import microgrid.web.SimulationController;
import microgrid.web.VillageController;
import microgrid.web.WebServer;

/**
 * Program entry point and COMPOSITION ROOT: the one place where all objects are
 * created and connected to each other. Every other class just receives the
 * objects it needs in its constructor (DEPENDENCY INJECTION), so the classes
 * stay small and do not depend on how the others are built.
 *
 * Options:  --port N      (default 8080)
 *           --no-browser  (do not open the browser)
 */
public class Main {

    private static final Path MAP_FILE = Path.of("data", "village-map.json");
    private static final Path DB_CONFIG = Path.of("data", "db.properties");
    private static final Path SCHEMA = Path.of("data", "schema.sql");
    private static final Path WEB_ROOT = Path.of("web");

    public static void main(String[] args) throws Exception {
        int port = 8080;
        boolean openBrowser = true;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--no-browser")) openBrowser = false;
            else if (args[i].equals("--port") && i + 1 < args.length) port = Integer.parseInt(args[++i]);
        }

        // 1. Village layout (from the map file) and database (tables + starting data)
        VillageMap map = MapLoader.load(MAP_FILE);
        Database db = Database.fromConfig(DB_CONFIG);
        db.runScript(SCHEMA);

        BuildingRepository buildingRepo = new JdbcBuildingRepository(db);
        BuildingTypeRepository typeRepo = new JdbcBuildingTypeRepository(db);
        ReadingRepository readingRepo = new JdbcReadingRepository(db);
        SettingsRepository settingsRepo = new JdbcSettingsRepository(db);
        boolean seeded = new DatabaseSeeder(typeRepo, buildingRepo, settingsRepo).seed(map.defaultBuildings());

        AuthService auth = new AuthService(new JdbcUserRepository(db), new JdbcSessionRepository(db), new PasswordHasher());
        auth.createDemoAccountIfMissing();

        // 2. Simulation, with its observers (notifications + hourly readings)
        NotificationService notifications = new NotificationService(new JdbcNotificationRepository(db));
        Microgrid grid = new Microgrid(buildingRepo, readingRepo.lastDay() + 1);
        grid.addHourListener(new GridAlertWatcher(notifications));
        grid.addHourListener(new ReadingRecorder(grid, readingRepo));
        BuildingService buildings = new BuildingService(buildingRepo, grid, new PlacementValidator(map), notifications);

        // 3. Web API: our own routes + the AI, live-data, simulation-lab and assistant modules
        Router router = new Router();
        new AuthController(auth).registerRoutes(router);
        new SimulationController(grid, buildings).registerRoutes(router);
        new VillageController(map, grid, buildings, typeRepo).registerRoutes(router);
        new NotificationController(notifications).registerRoutes(router);
        new ReportController(readingRepo, buildingRepo, settingsRepo).registerRoutes(router);

        VillageInfo village = map.info();
        WebServer server = new WebServer(port, WEB_ROOT, new AuthFilter(auth));
        server.mountApi("/api/ai/", new AiApiHandler(grid, notifications));
        server.mountApi("/api/live/", new LiveApiHandler(grid, notifications, village.name(), village.lat(), village.lon()));
        server.mountApi("/api/sim/", new SimulationApiHandler(grid, notifications));
        server.mountApi("/api/assistant/", new AssistantApiHandler(grid, notifications));
        server.mountApi("/api/", router);
        server.start();

        printBanner(port, db, village, seeded);
        if (openBrowser) openBrowser("http://localhost:" + port);
    }

    private static void printBanner(int port, Database db, VillageInfo village, boolean seeded) {
        System.out.println("==============================================");
        System.out.println("  Smart Microgrid Power Manager is running!");
        System.out.println("  Village : " + village.name() + ", " + village.district());
        System.out.println("  Database: " + db.describe() + (seeded ? " - default village created" : ""));
        System.out.println("  Open    : http://localhost:" + port);
        System.out.println("  Sign in : operator / microgrid123");
        System.out.println("  Press Ctrl+C to stop.");
        System.out.println("==============================================");
    }

    private static void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(new URI(url));
        } catch (Exception e) {
            System.out.println("Could not open a browser automatically - please open " + url);
        }
    }
}
