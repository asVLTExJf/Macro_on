#include <Geode/Geode.hpp>
#include <Geode/modify/PlayLayer.hpp>
#include <Geode/cocos/robtop/keyboard_dispatcher/CCKeyboardDispatcher.h>

using namespace geode::prelude;

namespace {
    // A tap sends a normal keyboard press followed by its release.
    void sendKey(cocos2d::enumKeyCodes key) {
        auto dispatcher = CCKeyboardDispatcher::get();
        if (!dispatcher) return;

        dispatcher->dispatchKeyboardMSG(key, true, false, 0.0);
        dispatcher->dispatchKeyboardMSG(key, false, false, 0.0);
    }

    cocos2d::enumKeyCodes keyFromSetting(std::string const& value) {
        if (value.empty()) return cocos2d::KEY_Q;
        switch (value[0]) {
            case 'A': return cocos2d::KEY_A;
            case 'B': return cocos2d::KEY_B;
            case 'C': return cocos2d::KEY_C;
            case 'D': return cocos2d::KEY_D;
            case 'E': return cocos2d::KEY_E;
            case 'F': return cocos2d::KEY_F;
            case 'G': return cocos2d::KEY_G;
            case 'H': return cocos2d::KEY_H;
            case 'I': return cocos2d::KEY_I;
            case 'J': return cocos2d::KEY_J;
            case 'K': return cocos2d::KEY_K;
            case 'L': return cocos2d::KEY_L;
            case 'M': return cocos2d::KEY_M;
            case 'N': return cocos2d::KEY_N;
            case 'O': return cocos2d::KEY_O;
            case 'P': return cocos2d::KEY_P;
            case 'Q': return cocos2d::KEY_Q;
            case 'R': return cocos2d::KEY_R;
            case 'S': return cocos2d::KEY_S;
            case 'T': return cocos2d::KEY_T;
            case 'U': return cocos2d::KEY_U;
            case 'V': return cocos2d::KEY_V;
            case 'W': return cocos2d::KEY_W;
            case 'X': return cocos2d::KEY_X;
            case 'Y': return cocos2d::KEY_Y;
            case 'Z': return cocos2d::KEY_Z;
            default: return cocos2d::KEY_Q;
        }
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

        auto mod = Mod::get();
        const cocos2d::enumKeyCodes keys[] = {
            keyFromSetting(mod->getSettingValue<std::string>("zone-1-key")),
            keyFromSetting(mod->getSettingValue<std::string>("zone-2-key")),
            keyFromSetting(mod->getSettingValue<std::string>("zone-3-key"))
        };

        // Temporary prototype layout: three transparent 76x76 touch zones.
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
