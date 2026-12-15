#include <Geode/Geode.hpp>
#include <Geode/modify/EditorUI.hpp>

using namespace geode::prelude;

class $modify(AIDecoratorEditorUI, EditorUI) {
    bool init(LevelEditorLayer* editorLayer) {
        if (!EditorUI::init(editorLayer)) {
            return false;
        }

        auto winSize = CCDirector::get()->getWinSize();
        auto menu = CCMenu::create();
        if (!menu) return true;

        menu->setID("ai-decorator-menu"_spr);
        menu->setPosition({0.f, 0.f});

        auto buttonSprite = ButtonSprite::create("AI Decorator", 90, 0, 0.45f, false, "goldFont.fnt", "GJ_button_01.png", 30.f);
        if (!buttonSprite) return true;

        auto button = CCMenuItemSpriteExtra::create(
            buttonSprite,
            this,
            menu_selector(AIDecoratorEditorUI::onAIDecorator)
        );
        if (!button) return true;

        button->setPosition({winSize.width - 68.f, winSize.height - 38.f});
        menu->addChild(button);
        this->addChild(menu, 10000);

        return true;
    }

    void onAIDecorator(CCObject*) {
        auto mod = Mod::get();
        auto apiUrl = mod->getSettingValue<std::string>("api-url");
        auto model = mod->getSettingValue<std::string>("api-model");
        auto apiKey = mod->getSettingValue<std::string>("api-key");

        std::string status;
        if (apiKey.empty()) {
            status = "Сначала укажи API key в настройках мода Geode.\n\n"
                     "API URL: " + apiUrl + "\nМодель: " + model;
        } else {
            status = "Настройки API найдены.\n\n"
                     "Это ранняя версия интерфейса. Анализ уровня, запрос к ИИ "
                     "и автоматическое размещение декораций ещё не подключены.";
        }

        FLAlertLayer::create("AI Decorator", status, "OK")->show();
    }
};
