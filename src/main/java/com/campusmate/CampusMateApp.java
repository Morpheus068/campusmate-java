package com.campusmate;

import com.campusmate.config.AppConfig;
import com.campusmate.controller.*;
import com.campusmate.web.ApiServer;
import com.campusmate.web.Router;
import com.campusmate.web.StaticFileHandler;
import com.campusmate.web.WebServer;
import java.util.List;
import java.util.logging.Logger;

/**
 * CampusMate - University Academic Management System.
 * Entry point: builds the application, prepares the JSON data folder,
 * registers every controller and starts the web server.
 *
 * Run: mvn compile exec:java   or   run.bat / ./run.sh   then open http://localhost:8080
 */
public class CampusMateApp {

    private static final Logger LOG = Logger.getLogger(CampusMateApp.class.getName());

    public static void main(String[] args) throws Exception {
        System.setProperty("java.util.logging.SimpleFormatter.format", "%1$tH:%1$tM:%1$tS %4$-7s %3$s - %5$s%6$s%n");
        boolean seed = !List.of(args).contains("--no-demo-data");

        AppConfig config = new AppConfig();
        AppContext app = new AppContext(config);
        app.initializeStorage(seed);

        Router router = new Router();
        List<Controller> controllers = List.of(
                new AuthController(app), new CommonController(app), new StudentController(app),
                new TeacherController(app), new AdminController(app), new AIController(app));
        for (Controller c : controllers) c.register(router); // polymorphic call

        int port = config.port();
        WebServer server = new WebServer(config.get("HOST", "0.0.0.0"), port,
                new ApiServer(router, app.sessions, app.repos.users), new StaticFileHandler());
        server.start();
        app.automation.startScheduler();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            app.automation.stop();
            server.stop();
            LOG.info("CampusMate stopped.");
        }));

        System.out.println();
        System.out.println("  CampusMate is running  ->  http://localhost:" + port);
        System.out.println("  Data folder: " + app.storage.getDataDir());
        System.out.println("  API routes : " + router.size());
        System.out.println("  AI         : " + (app.aiProvider.isConfigured()
                ? app.aiProvider.name() + " / " + app.aiProvider.model()
                : "not configured (set AI_PROVIDER and AI_API_KEY in .env)"));
        System.out.println("  Demo logins: admin/admin123 | teacher/teacher123 | student/student123");
        System.out.println("  Press Ctrl+C to stop.");
        System.out.println();
    }
}
