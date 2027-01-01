package lab.idrive.feature.rhmi.hu

import org.w3c.dom.Element
import org.w3c.dom.Node
import javax.xml.parsers.DocumentBuilderFactory

internal object HuActionXmlParser {
    fun parse(xml: String): HuActionMap {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
        val doc = factory.newDocumentBuilder().parse(xml.byteInputStream())
        val combinedToRa = linkedMapOf<Int, Int>()
        doc.getElementsByTagName("combinedAction").let { nodes ->
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                val combinedId = el.getAttribute("id").toIntOrNull() ?: continue
                val ra = firstChildId(el, "raAction") ?: continue
                combinedToRa[combinedId] = ra
            }
        }
        val hmiStates = mutableSetOf<Int>()
        for (tag in arrayOf("hmiState", "audioHmiState", "toolbarHmiState", "plainHmiState", "popupHmiState")) {
            doc.getElementsByTagName(tag).let { nodes ->
                for (i in 0 until nodes.length) {
                    (nodes.item(i) as Element).getAttribute("id").toIntOrNull()?.let { hmiStates += it }
                }
            }
        }
        val bindings = linkedMapOf<Int, HuActionBinding>()
        fun wireId(attr: String): Int? {
            val raw = attr.toIntOrNull() ?: return null
            return combinedToRa[raw] ?: raw.takeIf { raw !in combinedToRa.keys }
        }
        fun register(attrName: String, raw: String, componentId: Int, listModel: Int?, kind: String) {
            val wire = wireId(raw) ?: raw.toIntOrNull() ?: return
            when {
                attrName == "selectAction" || attrName.endsWith("selectAction") ->
                    bindings[wire] = HuActionBinding.Mark(componentId, listModel, label(componentId, listModel, "mark"))
                attrName == "changeAction" ->
                    bindings[wire] = HuActionBinding.ValueChange(componentId, listModel, label(componentId, listModel, "change"))
                else ->
                    bindings[wire] = HuActionBinding.Press(componentId, listModel, label(componentId, listModel, kind))
            }
        }
        walkElements(doc.documentElement) { el ->
            val tag = el.tagName
            val componentId = el.getAttribute("id").toIntOrNull() ?: 0
            val listModel = el.getAttribute("model").toIntOrNull()
                ?: el.getAttribute("listModel").toIntOrNull()
            when (tag) {
                "list", "button", "entryButton", "gauge", "instrumentCluster", "input", "audioHmiState" -> {
                    for (i in 0 until el.attributes.length) {
                        val attr = el.attributes.item(i) as org.w3c.dom.Attr
                        val name = attr.name
                        if (!isActionAttribute(name)) continue
                        val value = attr.value
                        if (value.isBlank()) continue
                        val kind = when (tag) {
                            "list" -> if (name == "selectAction") "mark list" else "press list"
                            "entryButton" -> "press entry"
                            "input" -> when (name) {
                                "action" -> "search"
                                "suggestAction" -> "suggest"
                                "resultAction" -> "result"
                                else -> "press input"
                            }
                            "audioHmiState" -> "press audio"
                            "instrumentCluster" -> "press ic"
                            "gauge" -> "press gauge"
                            else -> "press $tag"
                        }
                        register(name, value, componentId, listModel, kind)
                    }
                }
            }
        }
        val wireIds = bindings.keys.toSet()
        return HuActionMap(bindings, hmiStates, wireIds, combinedToRa.keys)
    }

    private fun isActionAttribute(name: String): Boolean =
        name == "action" ||
            name == "selectAction" ||
            name == "changeAction" ||
            name.endsWith("Action") && name != "linkAction"

    private fun walkElements(root: Node, visit: (Element) -> Unit) {
        if (root is Element) visit(root)
        val children = root.childNodes
        for (i in 0 until children.length) {
            walkElements(children.item(i), visit)
        }
    }

    private fun firstChildId(parent: Element, tag: String): Int? {
        val nodes = parent.getElementsByTagName(tag)
        if (nodes.length == 0) return null
        return (nodes.item(0) as Element).getAttribute("id").toIntOrNull()
    }

    private fun label(componentId: Int, listModel: Int?, kind: String): String =
        buildString {
            append(kind)
            if (componentId != 0) append(" c$componentId")
            listModel?.let { append(" m$it") }
        }
}