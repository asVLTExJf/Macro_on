#include <Geode/Geode.hpp>
#include <Geode/modify/PlayLayer.hpp>
#include <Geode/cocos/robtop/keyboard_dispatcher/CCKeyboardDispatcher.h>

using namespace geode::prelude;

namespace {
    // A tap sends a normal keyboard press followed by its release.
    // These are keyboard events, not direct player jump calls.
    void sendKey(cocos2d::enumKeyCodes key) {
        auto dispatcher = CCKeyboardDispatcher::get();
        if (!dispatcher) return;

        dispatcher->dispatchKeyboardMSG(key, true, false, 0.0);
        dispatcher->dispatchKeyboardMSG(key, false, false, 0.0);
    }
}

class $modify(InvisibleKeysPlayLayer, PlayLayer) {
    bool init(GJGameLevel* level, bool useReplay, bool dontCreateObjects) {
        if (!PlayLayer::init(level, useReplay, dontCreateObjects)) {
            return false;
        }

        auto win = CCDirector::get()->getWinSize();
        auto menu = CCMenu::create();
        menu->setID("invisible-keys-touch-menu"_spr);
        menu->setPosition({0.f, 0.f});

        // Temporary prototype layout: three transparent 76x76 touch zones.
        // The key picker and movable zone editor are the next implementation step.
        const cocos2d::enumKeyCodes keys[] = {
            cocos2d::KEY_Q,
            cocos2d::KEY_W,
            cocos2d::KEY_E
        };

        const float y = 62.f;
        const float spacing = 88.f;
        const float startX = win.width - 3.f * spacing + 44.f;

        for (int i = 0; i < 3; ++i) {
            auto hitArea = CCLayerColor::create({255, 255, 255, 0}, 76.f, 76.f);
            if (!hitArea) continue;

            auto button = CCMenuItemSpriteExtra::create(
                hitArea,
                this,
                menu_selector(InvisibleKeysPlayLayer::onInvisibleKey)
            );
            if (!button) continue;

            button->setTag(static_cast<int>(keys[i]));
            button->setPosition({startX + i * spacing, y});
            menu->addChild(button);
        }

        this->addChild(menu, 10000);
        return true;
    }

    void onInvisibleKey(CCObject* sender) {
        auto item = typeinfo_cast<CCMenuItem*>(sender);
        if (!item) return;
        sendKey(static_cast<cocos2d::enumKeyCodes>(item->getTag()));
    }
};
