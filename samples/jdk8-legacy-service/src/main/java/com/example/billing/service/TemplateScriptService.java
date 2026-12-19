package com.example.billing.service;

import jdk.nashorn.api.scripting.JSObject;
import org.springframework.stereotype.Service;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

@Service
public class TemplateScriptService {

    private final ScriptEngine engine = new ScriptEngineManager().getEngineByName("nashorn");

    public Object evaluate(String script) throws ScriptException {
        Object result = engine.eval(script);
        return result instanceof JSObject ? ((JSObject) result).getMember("value") : result;
    }

    public ScriptEngine fallbackEngine() {
        return new ScriptEngineManager().getEngineByName("javascript");
    }
}
