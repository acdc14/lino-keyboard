package io.github.acdc14.lino.brand

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** The brand sources and store assets (021), read from the repo (module working directory). */
object BrandFiles {
    val SRC = File("../brand/src")
    val STORE = File("../brand/store")
    val LAYERS = listOf("launcher-background", "launcher-foreground", "launcher-monochrome")
    val LOGOS = listOf("logo-light", "logo-dark", "logo-mono")

    /** One filled shape of an SVG or vector drawable. */
    data class Shape(val color: String, val pathData: String, val evenOdd: Boolean)

    fun svg(name: String): Element = parse(File(SRC, "$name.svg"))

    fun parse(file: File): Element = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        .newDocumentBuilder().parse(file).documentElement

    fun svgShapes(name: String): List<Shape> = paths(svg(name)).map {
        Shape(it.getAttribute("fill").uppercase(), it.getAttribute("d"), it.getAttribute("fill-rule") == "evenodd")
    }

    /** Every fill and stroke color used anywhere in the SVG. */
    fun svgColors(name: String): Set<String> {
        val all = svg(name).getElementsByTagName("*")
        return (0 until all.length).flatMap { i ->
            val e = all.item(i) as Element
            listOf("fill", "stroke").map { e.getAttribute(it) }.filter { it.isNotEmpty() && it != "none" }
        }.map { it.uppercase() }.toSet()
    }

    fun paths(root: Element): List<Element> {
        val nodes = root.getElementsByTagName("path")
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }
}
