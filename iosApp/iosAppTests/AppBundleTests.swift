import XCTest
@testable import MusicPlayer

final class AppBundleTests: XCTestCase {
    private let traditionalChinese =
        "允許後，清單會列出「音樂」App 中可播放的歌曲。歌曲只在這台裝置上讀取，不會上傳。"

    func testBackgroundAudioIsDeclared() {
        let modes = Bundle.main.object(forInfoDictionaryKey: "UIBackgroundModes") as? [String]
        XCTAssertEqual(modes, ["audio"])
    }

    func testMusicPermissionTextIsTraditionalChineseForEveryChinese() throws {
        for language in ["zh-Hant-TW", "zh-Hant-HK", "zh-Hans-CN"] {
            XCTAssertEqual(try musicPermissionText(for: language), traditionalChinese, language)
        }
    }

    func testMusicPermissionTextIsEnglishForOtherLanguages() throws {
        for language in ["en-US", "ja-JP"] {
            XCTAssertTrue(try musicPermissionText(for: language).hasPrefix("Allow access"), language)
        }
    }

    func testWidgetHasTheVersionOfTheApp() throws {
        for key in ["CFBundleShortVersionString", "CFBundleVersion"] {
            let version = Bundle.main.object(forInfoDictionaryKey: key) as? String
            XCTAssertNotNil(version)
            XCTAssertEqual(try widget().object(forInfoDictionaryKey: key) as? String, version, key)
        }
    }

    func testWidgetTextsAreTraditionalChineseForEveryChineseAndEnglishForOtherLanguages() throws {
        let texts = [
            "Open the app to load songs": "開啟 app 載入歌曲",
            "No song found": "未找到歌曲",
            "Control music playback.": "控制音樂播放。",
            "Previous": "上一首",
            "Play": "播放",
            "Pause": "暫停",
            "Next": "下一首"
        ]
        for (english, chinese) in texts {
            for language in ["zh-Hant-TW", "zh-Hant-HK", "zh-Hans-CN"] {
                XCTAssertEqual(try text(english, "Localizable", in: widget(), for: language), chinese, language)
            }
            for language in ["en-US", "ja-JP"] {
                XCTAssertEqual(try text(english, "Localizable", in: widget(), for: language), english, language)
            }
        }
    }

    func testAppAndWidgetShareAFolder() {
        XCTAssertNotNil(WidgetState.folder)
    }

    private func widget() throws -> Bundle {
        let plugIns = try XCTUnwrap(Bundle.main.builtInPlugInsURL)
        return try XCTUnwrap(Bundle(url: plugIns.appending(path: "MusicWidget.appex")))
    }

    private func musicPermissionText(for language: String) throws -> String {
        try text("NSAppleMusicUsageDescription", "InfoPlist", in: .main, for: language)
    }

    private func text(_ key: String, _ table: String, in bundle: Bundle, for language: String) throws -> String {
        let folder = try XCTUnwrap(
            Bundle.preferredLocalizations(from: bundle.localizations, forPreferences: [language]).first
        )
        let path = try XCTUnwrap(bundle.path(forResource: folder, ofType: "lproj"), "\(folder) for \(language)")
        return try XCTUnwrap(Bundle(path: path)).localizedString(forKey: key, value: nil, table: table)
    }
}
