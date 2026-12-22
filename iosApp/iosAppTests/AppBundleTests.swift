import XCTest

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

    private func musicPermissionText(for language: String) throws -> String {
        let folder = try XCTUnwrap(
            Bundle.preferredLocalizations(
                from: Bundle.main.localizations,
                forPreferences: [language]
            ).first
        )
        let path = try XCTUnwrap(Bundle.main.path(forResource: folder, ofType: "lproj"))
        let bundle = try XCTUnwrap(Bundle(path: path))
        return bundle.localizedString(
            forKey: "NSAppleMusicUsageDescription",
            value: nil,
            table: "InfoPlist"
        )
    }
}
