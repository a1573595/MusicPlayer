import Shared
import UIKit

/// Holds the shared UI and does for it what only a view controller can do.
final class HostController: UIViewController {
    private var isStatusBarHidden = false {
        didSet { setNeedsStatusBarAppearanceUpdate() }
    }

    override var prefersStatusBarHidden: Bool { isStatusBarHidden }

    override func viewDidLoad() {
        super.viewDidLoad()

        let content = MainViewControllerKt.MainViewController { [weak self] isHidden in
            self?.isStatusBarHidden = isHidden.boolValue
        }
        addChild(content)
        content.view.frame = view.bounds
        content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content.view)
        content.didMove(toParent: self)
    }
}
