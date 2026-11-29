import AVFAudio
import QuranForWomenUI
import UIKit
import UserNotifications

/// Starts the shared Kotlin app and hands it the few things only iOS can:
/// the audio session, links, notification taps, and the status bar.
@main
final class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    var window: UIWindow?

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?
    ) -> Bool {
        // Recitation plays with the ring switch on silent, as a reading app's audio should.
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio)
        UNUserNotificationCenter.current().delegate = self
        IosApp.shared.start()
        #if DEBUG
        // App Store screenshots from the simulator: `-demo` opens as a returning reader,
        // `-link quranforwomen://...` opens that screen.
        let arguments = ProcessInfo.processInfo.arguments
        if arguments.contains("-demo") { IosApp.shared.prepareDemo() }
        if let index = arguments.firstIndex(of: "-link"), index + 1 < arguments.count {
            IosApp.shared.open(link: arguments[index + 1])
        }
        #endif

        let window = UIWindow(frame: UIScreen.main.bounds)
        window.rootViewController = HostController()
        window.makeKeyAndVisible()
        self.window = window
        return true
    }

    func applicationDidBecomeActive(_ application: UIApplication) {
        IosApp.shared.becameActive()
    }

    /// quranforwomen://verse/2:255 and the other app links.
    func application(_ app: UIApplication, open url: URL, options: [UIApplication.OpenURLOptionsKey: Any] = [:]) -> Bool {
        IosApp.shared.open(link: url.absoluteString)
        return true
    }

    /// A reminder that arrives while the app is open still shows.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound])
    }

    /// A tapped reminder opens where it points; "I prayed" marks the prayer.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let info = response.notification.request.content.userInfo
        if response.actionIdentifier == "PRAYED",
           let prayer = info["prayer"] as? String,
           let time = info["time"] as? Double {
            IosApp.shared.prayed(prayer: prayer, timeMillis: time)
        } else if let link = info["link"] as? String {
            IosApp.shared.open(link: link)
        }
        completionHandler()
    }
}

/// Hosts the Compose screens and answers the status bar questions iOS asks
/// with what the current screen wants.
final class HostController: UIViewController {
    private let compose = MainViewControllerKt.MainViewController()

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(named: "LaunchBackground")
        addChild(compose)
        compose.view.frame = view.bounds
        compose.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(compose.view)
        compose.didMove(toParent: self)
        StatusBar.shared.onChange = { [weak self] in
            UIView.animate(withDuration: 0.25) { self?.setNeedsStatusBarAppearanceUpdate() }
        }
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        StatusBar.shared.lightIcons ? .lightContent : .darkContent
    }

    override var prefersStatusBarHidden: Bool { StatusBar.shared.hidden }

    override var preferredStatusBarUpdateAnimation: UIStatusBarAnimation { .fade }
}
