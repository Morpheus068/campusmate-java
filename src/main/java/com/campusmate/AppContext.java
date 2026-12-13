package com.campusmate;

import com.campusmate.ai.AIService;
import com.campusmate.ai.provider.AIProvider;
import com.campusmate.ai.provider.AIProviderFactory;
import com.campusmate.ai.tools.AdminToolkit;
import com.campusmate.ai.tools.StudentToolkit;
import com.campusmate.ai.tools.TeacherToolkit;
import com.campusmate.ai.tools.ToolRegistry;
import com.campusmate.automation.AutomationEngine;
import com.campusmate.config.AppConfig;
import com.campusmate.repository.Repositories;
import com.campusmate.security.PasswordHasher;
import com.campusmate.security.Pbkdf2PasswordHasher;
import com.campusmate.service.*;
import com.campusmate.service.grading.GradingScheme;
import com.campusmate.service.grading.UgcGradingScheme;
import com.campusmate.storage.DemoDataSeeder;
import com.campusmate.storage.JsonFileStorage;
import com.campusmate.storage.StorageInitializer;
import com.campusmate.web.SessionManager;

/**
 * Composition root: creates every object once and wires them together
 * ("manual dependency injection"). Spring would do this automatically; here
 * it is explicit so you can see how the layers depend on each other:
 *
 *   Controllers -> Services -> Repositories -> JsonFileStorage -> data/*.json
 */
public class AppContext {

    public final AppConfig config;
    public final JsonFileStorage storage;
    public final Repositories repos;
    public final PasswordHasher hasher = new Pbkdf2PasswordHasher();
    public final GradingScheme grading = new UgcGradingScheme();
    public final SessionManager sessions = new SessionManager();

    public final AuditService audit;
    public final NotificationService notifications;
    public final SettingsService settings;
    public final AuthService auth;
    public final CourseService courses;
    public final AcademicService academic;
    public final EnrollmentService enrollments;
    public final AttendanceService attendance;
    public final ExamService exams;
    public final AssignmentService assignments;
    public final MarkService marks;
    public final ResultService results;
    public final CgpaPlannerService planner;
    public final AnnouncementService announcements;
    public final ReminderService reminders;
    public final TeacherEvaluationService evaluations;
    public final UserAdminService userAdmin;
    public final ImportExportService importExport;
    public final DashboardService dashboard;
    public final AutomationEngine automation;
    public final AIProvider aiProvider;
    public final ToolRegistry toolRegistry = new ToolRegistry();
    public final AIService ai;

    public AppContext(AppConfig config) {
        this.config = config;
        storage = new JsonFileStorage(config.dataDir(), config.backupDir(), 10);
        repos = new Repositories(storage);

        audit = new AuditService(repos);
        notifications = new NotificationService(repos);
        settings = new SettingsService(repos, audit);
        auth = new AuthService(repos, hasher, audit);
        courses = new CourseService(repos, audit, notifications);
        academic = new AcademicService(repos, audit);
        enrollments = new EnrollmentService(repos, courses, settings, notifications, audit);
        attendance = new AttendanceService(repos, courses, settings, notifications, audit);
        exams = new ExamService(repos, courses, notifications, audit);
        assignments = new AssignmentService(repos, courses, notifications, audit);
        marks = new MarkService(repos, courses, notifications, audit);
        results = new ResultService(repos, courses, grading, notifications, audit);
        planner = new CgpaPlannerService(repos, results);
        announcements = new AnnouncementService(repos, courses, notifications, audit);
        reminders = new ReminderService(repos);
        evaluations = new TeacherEvaluationService(repos, courses);
        userAdmin = new UserAdminService(repos, auth, audit, sessions);
        importExport = new ImportExportService(repos, userAdmin, storage, audit);
        dashboard = new DashboardService(repos, courses, attendance, exams, assignments, results, announcements,
                reminders, notifications, settings);
        automation = new AutomationEngine(this);

        aiProvider = AIProviderFactory.create(config);
        toolRegistry.register(new StudentToolkit(this));
        toolRegistry.register(new TeacherToolkit(this));
        toolRegistry.register(new AdminToolkit(this));
        ai = new AIService(aiProvider, toolRegistry, repos, settings, courses, audit);
    }

    public void initializeStorage(boolean seedDemoData) {
        new StorageInitializer(storage, repos, new DemoDataSeeder(repos, hasher, grading)).initialize(seedDemoData);
    }
}
