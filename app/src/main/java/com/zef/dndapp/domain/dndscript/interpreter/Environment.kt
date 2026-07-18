package com.zef.dndapp.domain.dndscript.interpreter

class Environment(val parent: Environment? = null) {

    private val values = mutableMapOf<String, Value>()

    fun define(name: String, value: Value) {
        values[name] = value
    }

    fun get(name: String): Value {
        val v = values[name]
        if (v != null) return v
        return parent?.get(name) ?: throw InterpreterException("Undefined variable '$name'")
    }

    fun set(name: String, value: Value) {
        if (values.containsKey(name)) {
            values[name] = value
        } else if (parent != null) {
            parent.set(name, value)
        } else {
            values[name] = value
        }
    }

    fun contains(name: String): Boolean = values.containsKey(name) || (parent?.contains(name) == true)

    fun copy(): Environment {
        val env = Environment(parent)
        env.values.putAll(values)
        return env
    }
}
