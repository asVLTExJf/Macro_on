#include <Geode/Geode.hpp>
#include <Geode/modify/EditorUI.hpp>
#include <Geode/binding/LevelEditorLayer.hpp>
#include <Geode/binding/GameObject.hpp>
#include <Geode/utils/cocos.hpp>
#include <Geode/utils/web.hpp>
#include <Geode/ui/Popup.hpp>
#include <algorithm>
#include <cmath>
#include <set>
#include <sstream>
using namespace geode::prelude;

namespace {
std::string n(float v) { return fmt::format("{:.2f}", v); }

std::string levelSummary(LevelEditorLayer* editor, std::set<int>& palette) {
    auto all = editor->getAllObjects();
    if (!all || all->count() == 0) return "The level is empty.";
    float minX=1e9f,maxX=-1e9f,minY=1e9f,maxY=-1e9f;
    int total=all->count(), index=0, stride=std::max(1,total/450);
    std::ostringstream out;
    std::vector<std::string> sample;
    for (auto obj : CCArrayExt<GameObject*>(all)) {
        auto p=obj->getPosition();
        minX=std::min(minX,p.x); maxX=std::max(maxX,p.x);
        minY=std::min(minY,p.y); maxY=std::max(maxY,p.y);
        if (obj->m_isDecoration || obj->m_isDecoration2) palette.insert(obj->m_objectID);
        if (index%stride==0 && sample.size()<450) {
            sample.push_back(fmt::format("id={},x={},y={},rot={},scale={},deco={}",
                obj->m_objectID,n(p.x),n(p.y),n(obj->getRotation()),n(obj->m_scaleX),
                (obj->m_isDecoration||obj->m_isDecoration2)?"yes":"no"));
        }
        ++index;
    }
    out<<"Whole level; objects="<<total<<"; bounds x="<<n(minX)<<".."<<n(maxX)
       <<", y="<<n(minY)<<".."<<n(maxY)<<"\nDecoration IDs allowed: ";
    if (palette.empty()) out<<"none";
    for (int id:palette) out<<id<<",";
    out<<"\nSampled object layout across the whole level:\n";
    for (auto const& line:sample) out<<line<<"\n";
    return out.str();
}
}

class DecoratorPopup final : public Popup {
    Ref<LevelEditorLayer> m_editor;
    TextInput* m_prompt=nullptr;
    CCLabelBMFont* m_status=nullptr;
    TaskHolder<web::WebResponse> m_task;

    bool init(LevelEditorLayer* editor) {
        if (!Popup::init(360.f,190.f)) return false;
        m_editor=editor;
        this->setTitle("AI Decorator");
        auto hint=CCLabelBMFont::create("Describe the style for the entire level","chatFont.fnt");
        hint->setScale(.55f); hint->setPosition({180,140}); m_mainLayer->addChild(hint);
        m_prompt=TextInput::create(310,"Example: blue-purple glow, detailed blocks","chatFont.fnt");
        m_prompt->setCommonFilter(CommonFilter::Any); m_prompt->setMaxCharCount(240);
        m_prompt->setPosition({180,103}); m_mainLayer->addChild(m_prompt);
        m_status=CCLabelBMFont::create("AI reuses decoration objects already in this level.","chatFont.fnt");
        m_status->setScale(.43f); m_status->setPosition({180,65}); m_mainLayer->addChild(m_status);
        auto spr=ButtonSprite::create("Generate",90,0,.7f,false,"goldFont.fnt","GJ_button_01.png",30.f);
        auto btn=CCMenuItemSpriteExtra::create(spr,this,menu_selector(DecoratorPopup::onGenerate));
        btn->setPosition({180,28}); m_buttonMenu->addChild(btn);
        return true;
    }

    void status(std::string const& s) {
        if (!m_status) return;
        m_status->setString(s.c_str());
        m_status->limitLabelWidth(320,.48f,.1f);
    }

    void onGenerate(CCObject*) {
        if (!m_editor) return status("Editor is no longer available.");
        auto promptValue=m_prompt->getString();
        std::string prompt(promptValue.c_str());
        if (prompt.empty()) return status("Enter a decoration description.");
        auto mod=Mod::get();
        auto url=mod->getSettingValue<std::string>("api-url");
        auto model=mod->getSettingValue<std::string>("api-model");
        auto key=mod->getSettingValue<std::string>("api-key");
        if (key.empty()) return status("Add your API key in Geode mod settings.");

        std::set<int> palette;
        auto summary=levelSummary(m_editor,palette);
        if (palette.empty()) return status("No existing decoration objects found. Add some deco objects first.");

        matjson::Value messages=matjson::Value::array();
        messages.push(matjson::makeObject({
            {"role","system"},
            {"content","You decorate Geometry Dash 2.2081 levels. Return ONLY JSON in this exact shape: {\"objects\":[{\"id\":1234,\"x\":100,\"y\":200,\"rotation\":0,\"scale\":1}]}. Decorate the FULL level bounds, distributing objects throughout the level. Use ONLY IDs from the existing decoration palette. Never create blocks, hazards, portals, triggers, coins, or gameplay objects. Do not edit existing objects. Keep coordinates within bounds. Maximum 180 new objects. No markdown."}
        }));
        messages.push(matjson::makeObject({
            {"role","user"},{"content","Decoration request: "+prompt+"\n\n"+summary}
        }));
        matjson::Value body=matjson::makeObject({
            {"model",model},{"messages",messages},{"temperature",0.65},{"max_completion_tokens",6000}
        });
        web::WebRequest req;
        req.header("Authorization","Bearer "+key);
        req.header("Content-Type","application/json");
        req.timeout(std::chrono::seconds(90));
        req.bodyJSON(body);
        status("Sending the whole-level layout to AI...");
        auto self=Ref(this);
        m_task.spawn(req.post(url),[self,palette=std::move(palette)](web::WebResponse res) mutable {
            if (!self) return;
            if (res.code()<200 || res.code()>=300) {
                auto err=res.string().unwrapOr("No response body");
                return self->status(fmt::format("API error {}: {}",res.code(),err.substr(0,160)));
            }
            auto raw=res.string().unwrapOr("");
            auto envelope=matjson::parse(raw);
            if (!envelope) return self->status("Cannot parse API response.");
            auto content=envelope.unwrap()["choices"][0]["message"]["content"].asString();
            if (!content) return self->status("AI returned no text.");
            auto text=content.unwrap();
            auto a=text.find('{'), b=text.rfind('}');
            if (a==std::string::npos || b<=a) return self->status("AI did not return a JSON plan.");
            auto plan=matjson::parse(text.substr(a,b-a+1));
            if (!plan) return self->status("AI returned invalid JSON. Try a simpler prompt.");
            auto arr=plan.unwrap()["objects"].asArray();
            if (!arr) return self->status("JSON plan has no objects array.");
            std::string encoded;
            int count=0;
            for (auto const& item:arr.unwrap()) {
                auto id=item["id"].asInt(); auto x=item["x"].as<double>(); auto y=item["y"].as<double>();
                if (!id || !x || !y) continue;
                int objectID=static_cast<int>(id.unwrap());
                float px=static_cast<float>(x.unwrap()), py=static_cast<float>(y.unwrap());
                if (!palette.contains(objectID) || !std::isfinite(px) || !std::isfinite(py)) continue;
                if (std::abs(px)>200000.f || std::abs(py)>20000.f) continue;
                float rot=static_cast<float>(item["rotation"].as<double>().unwrapOr(0.0));
                float scale=static_cast<float>(item["scale"].as<double>().unwrapOr(1.0));
                if (!std::isfinite(rot)) rot=0.f;
                if (!std::isfinite(scale)) scale=1.f;
                scale=std::clamp(scale,.25f,3.f);
                encoded+=fmt::format("1,{},2,{},3,{},6,{},32,{};",objectID,n(px),n(py),n(rot),n(scale));
                if (++count>=180) break;
            }
            if (encoded.empty()) return self->status("No valid decoration objects were generated.");
            if (!self->m_editor) return self->status("Editor closed before generation finished.");
            auto created=self->m_editor->createObjectsFromString(gd::string(encoded),false,false);
            if (!created || created->count()==0) return self->status("Geometry Dash could not insert the result.");
            self->status(fmt::format("Added {} decorations. Use Undo to revert.",created->count()));
        });
    }

public:
    static DecoratorPopup* create(LevelEditorLayer* editor) {
        auto ret=new DecoratorPopup();
        if (ret->init(editor)) { ret->autorelease(); return ret; }
        delete ret; return nullptr;
    }
};

class $modify(AIDecoratorEditorUI, EditorUI) {
    bool init(LevelEditorLayer* editor) {
        if (!EditorUI::init(editor)) return false;
        auto size=CCDirector::get()->getWinSize();
        auto menu=CCMenu::create(); if (!menu) return true;
        menu->setID("ai-decorator-menu"_spr); menu->setPosition({0,0});
        auto spr=ButtonSprite::create("AI Decorator",90,0,.45f,false,"goldFont.fnt","GJ_button_01.png",30.f);
        auto btn=CCMenuItemSpriteExtra::create(spr,this,menu_selector(AIDecoratorEditorUI::onAIDecorator));
        if (!btn) return true;
        btn->setPosition({size.width-68.f,size.height-38.f});
        menu->addChild(btn); this->addChild(menu,10000);
        return true;
    }
    void onAIDecorator(CCObject*) {
        if (auto popup=DecoratorPopup::create(m_editorLayer)) popup->show();
    }
};
