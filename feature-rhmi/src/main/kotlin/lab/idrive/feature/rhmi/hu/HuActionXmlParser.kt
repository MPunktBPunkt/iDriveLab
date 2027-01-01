package lab.idrive.feature.rhmi.hu

import org.w3c.dom.Element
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
        doc.getElementsByTagName("list").let { nodes ->
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                val listModel = el.getAttribute("model").toIntOrNull()
                val componentId = el.getAttribute("id").toIntOrNull() ?: 0
                el.getAttribute("selectAction").toIntOrNull()?.let { mark ->
                    bindings[mark] = HuActionBinding.Mark(
                        componentId,
                        listModel,
                        label(componentId, listModel, "mark"),
                    )
                }
                el.getAttribute("action").toIntOrNull()?.let { actionAttr ->
                    wireId(actionAttr.toString())?.let { press ->
                        bindings[press] = HuActionBinding.Press(
                            componentId,
                            listModel,
                            label(componentId, listModel, "press list"),
                        )
                    }
                }
            }
        }
        doc.getElementsByTagName("button").let { nodes ->
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                val componentId = el.getAttribute("id").toIntOrNull() ?: 0
                el.getAttribute("selectAction").toIntOrNull()?.let { mark ->
                    bindings[mark] = HuActionBinding.Mark(componentId, null, label(componentId, null, "mark button"))
                }
                el.getAttribute("action").toIntOrNull()?.let { actionAttr ->
                    wireId(actionAttr.toString())?.let { press ->
                        bindings[press] = HuActionBinding.Press(
                            componentId,
                            null,
                            label(componentId, null, "press button"),
                        )
                    }
                }
            }
        }
        val wireIds = bindings.keys.toSet()
        return HuActionMap(bindings, hmiStates, wireIds, combinedToRa.keys)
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