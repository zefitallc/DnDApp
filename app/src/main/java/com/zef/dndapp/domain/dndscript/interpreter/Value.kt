package com.zef.dndapp.domain.dndscript.interpreter

sealed class Value {
    data class NumberValue(val value: Double) : Value() {
        override fun toString() = if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
    }
    data class StringValue(val value: String) : Value() {
        override fun toString() = value
    }
    data class BoolValue(val value: Boolean) : Value() {
        override fun toString() = value.toString()
    }
    data class ListValue(val elements: List<Value>) : Value() {
        override fun toString() = elements.joinToString(", ", "[", "]")
    }
    data class DictValue(val entries: Map<String, Value>) : Value() {
        override fun toString() = entries.entries.joinToString(", ", "{", "}") { "\"${it.key}\": ${it.value}" }
    }
    data object NullValue : Value() {
        override fun toString() = "null"
    }

    fun asDouble(): Double = (this as NumberValue).value
    fun asString(): String = (this as StringValue).value
    fun asBool(): Boolean = (this as BoolValue).value
    fun asList(): List<Value> = (this as ListValue).elements
    fun asDict(): Map<String, Value> = (this as DictValue).entries
    fun isTruthy(): Boolean = when (this) {
        is NullValue -> false
        is BoolValue -> value
        is NumberValue -> value != 0.0
        is StringValue -> value.isNotEmpty()
        is ListValue -> elements.isNotEmpty()
        is DictValue -> entries.isNotEmpty()
        is NativeFunc -> true
        is NativeGameObj -> true
        is UserFunc -> true
    }
}

fun Number(value: Number) = Value.NumberValue(value.toDouble())
fun Str(value: String) = Value.StringValue(value)
fun Bool(value: Boolean) = Value.BoolValue(value)
fun List(values: List<Value>) = Value.ListValue(values)
fun Dict(entries: Map<String, Value>) = Value.DictValue(entries)
val Null get() = Value.NullValue
