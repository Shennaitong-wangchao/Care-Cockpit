import XCTest
@testable import CareCockpit

// X5 国际化合规测试：读取「已编译进 App bundle」的 Localizable.strings（en / zh-Hans），
// 断言关键合规文案 key 存在且双语齐全，并对英文译文扫描禁词（R6 因果词）与诊断性措辞（R5）。
// 中文禁词由 InsightEngineTests 覆盖，这里专扫英文。
//
// 注意：之前版本用 #filePath 直接读源码树里的 Localizable.xcstrings。源码位于 ~/Documents 下，
// 属 TCC 受保护目录；测试在模拟器沙盒内执行时，跨沙盒 open() 该路径会无限挂起（open 系统调用阻塞，
// 进程 0% CPU 卡死）。改为读「随 App 一起编译进 bundle」的 .lproj/Localizable.strings —— 全程在沙盒内，
// 且校验的是真正发版的产物，比读源文件更贴近实际。
final class LocalizationComplianceTests: XCTestCase {

    // 英文硬因果禁词（与模板表 §禁词 英文对应）+ 明确的诊断/处方性措辞。命中即 fail。
    // 注意：只匹配「肯定式」诊断/处方表述；合规免责声明里的 "not a diagnosis""does not offer diagnosis"
    // 是允许且被鼓励的，故不把裸词 "diagnosis"/"diagnose" 列入，避免误伤免责声明。
    private static let forbiddenEnglish = [
        "because", "therefore", "causes", "caused by", "leads to", "lead to",
        "results in", "due to", "proves that", "means you",
        // 诊断/处方性肯定表述（R5）：英文医疗文案不得出现。
        "you have a disorder", "you should take", "you must take",
        "we prescribe", "we diagnose", "you are diagnosed"
    ]

    // 必须双语齐全的关键合规 key（中文原文即 key）。漏 key 直接 fail，防止悬空引用。
    private static let requiredKeys = [
        "数据主权在你：默认不联网、不上传、不统计，所有记录都存在你这台设备上。健康数据可选接入、默认关闭，导入后同样只存本机、绝不外传，随时可以删除。",
        "睡眠接入是可选的，默认关闭。开启后 App 只读取系统里的睡眠数据并存到本机，绝不写回健康库，也不会联网上传。你可以随时关掉，或删掉已导入的数据。",
        "这里只帮你记录和整理状态，方便复查时和医生沟通，不提供诊断、处方或用药建议。具体用药方案请听医生的。",
        "如果出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请马上联系家人、医生或拨打急救电话。",
        "如果有紧急危险，请立刻拨打急救电话或联系医生。下面是你提前为自己准备的应急信息。",
        "和医生聊聊",
        "下面这些只根据你的记录汇总，不是诊断，也不替你下结论。"
    ]

    // 读取某个语言的已编译 Localizable.strings（沙盒内的 App bundle）。返回 key→译文 字典。
    private func loadStrings(localization: String) throws -> [String: String] {
        // 测试宿主即主 App，编译后的字符串表在 <App>.app/<lang>.lproj/Localizable.strings。
        let url = try XCTUnwrap(
            Bundle.main.url(
                forResource: "Localizable", withExtension: "strings",
                subdirectory: nil, localization: localization
            ),
            "App bundle 缺少 \(localization).lproj/Localizable.strings（String Catalog 是否参与编译？）"
        )
        // .strings 既可能是旧式文本也可能是二进制 plist；NSDictionary(contentsOf:) 两者都能读。
        let dict = try XCTUnwrap(
            NSDictionary(contentsOf: url) as? [String: String],
            "无法把 \(localization) Localizable.strings 解析为字符串字典：\(url.path)"
        )
        return dict
    }

    // 关键合规 key 都存在且有英文译文（双语齐全，不漏 key）。
    func testRequiredComplianceKeysHaveEnglish() throws {
        let en = try loadStrings(localization: "en")
        let zh = try loadStrings(localization: "zh-Hans")
        for key in Self.requiredKeys {
            // 中文基准必须有该 key。
            XCTAssertNotNil(zh[key], "zh-Hans 缺少关键合规 key：\(key)")
            // 英文译文存在且非空。
            let enValue = en[key]
            XCTAssertNotNil(enValue, "key 缺少英文译文：\(key)")
            XCTAssertFalse((enValue ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                           "key 英文译文为空：\(key)")
        }
    }

    // 所有英文译文扫描禁词与诊断性措辞（R5/R6 英文同样要守）。
    func testNoForbiddenWordsInAnyEnglishString() throws {
        let en = try loadStrings(localization: "en")
        XCTAssertFalse(en.isEmpty, "英文字符串表为空，无法扫描禁词")
        for (key, value) in en {
            let lower = value.lowercased()
            for word in Self.forbiddenEnglish {
                XCTAssertFalse(
                    lower.contains(word),
                    "英文文案命中禁词「\(word)」：key=\(key) → \(value)"
                )
            }
        }
    }

    // 源语言为 zh-Hans：中文字符串表里 key 与译文一致（基准语言恒等映射），证明中文为基准、英文为译文。
    func testSourceLanguageIsChinese() throws {
        let zh = try loadStrings(localization: "zh-Hans")
        XCTAssertFalse(zh.isEmpty, "zh-Hans 字符串表为空")
        // 基准语言的译文应等于 key 本身；抽查全部条目恒等。
        for (key, value) in zh {
            XCTAssertEqual(value, key, "zh-Hans 作为源语言，译文应与 key 一致：key=\(key) value=\(value)")
        }
    }
}
