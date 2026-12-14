package com.github.deadknight.aaproxycompanion.ui.console

internal data class AnsiPart(val text: String, val foreground: Int?, val background: Int?, val bold: Boolean, val italic: Boolean, val underline: Boolean)
internal object ConsoleAnsi {
    private val palette = intArrayOf(0x202020,0xcd5555,0x69c781,0xd2b75e,0x729de0,0xb980cc,0x56bdc6,0xd0d0d0,0x777777,0xff7777,0x8fea9a,0xffdb79,0x9bbdff,0xe1a4f5,0x8ae8ef,0xffffff)
    private val csi = Regex("(?:\u001b\\[|\u009b)[0-?]*[ -/]*[@-~]")
    private val osc = Regex("\u001b\\][^\u0007\u001b]*(?:\u0007|\u001b\\\\)")
    private fun rgb(r:Int,g:Int,b:Int) = (r.coerceIn(0,255) shl 16) or (g.coerceIn(0,255) shl 8) or b.coerceIn(0,255)
    private fun indexed(n:Int):Int? = when(n) {
        in 0..15 -> palette[n]
        in 16..231 -> { val x=n-16
            fun component(v:Int)=if(v==0) 0 else 55+40*v
            rgb(component(x/36),component(x/6%6),component(x%6)) }
        in 232..255 -> { val x=8+10*(n-232);rgb(x,x,x) }
        else -> null
    }
    fun parse(input:String):List<AnsiPart> {
        val text=osc.replace(input, ""); val result=mutableListOf<AnsiPart>()
        var fg:Int?=null;var bg:Int?=null;var bold=false;var italic=false;var underline=false;var pos=0
        fun emit(s:String){ val clean=s.filter { it=='\t' || it.code>=32 && it.code!=127 && it.code !in 128..159 };if(clean.isNotEmpty())result.add(AnsiPart(clean,fg,bg,bold,italic,underline)) }
        for(m in csi.findAll(text)){
            emit(text.substring(pos,m.range.first));pos=m.range.last+1
            if(!m.value.endsWith('m'))continue
            val prefix=if(m.value.startsWith('\u001b'))2 else 1
            val codes=m.value.substring(prefix,m.value.length-1).split(';').map { if(it.isEmpty())0 else it.toIntOrNull() ?: -1 }
            var i=0
            while(i<codes.size){ val c=codes[i++];when(c){
                0->{fg=null;bg=null;bold=false;italic=false;underline=false}
                1->bold=true;3->italic=true;4->underline=true;22->bold=false;23->italic=false;24->underline=false
                in 30..37->fg=palette[c-30];in 90..97->fg=palette[c-90+8];39->fg=null
                in 40..47->bg=palette[c-40];in 100..107->bg=palette[c-100+8];49->bg=null
                38,48->{ val mode=codes.getOrNull(i++) ?: break; val color=when(mode){5->indexed(codes.getOrNull(i++) ?: -1);2->{if(i+2>=codes.size)break;val r=codes[i++];val g=codes[i++];val b=codes[i++];if(listOf(r,g,b).all{it in 0..255})rgb(r,g,b)else null};else->null};if(color!=null){if(c==38)fg=color else bg=color} }
            }}
        }
        emit(text.substring(pos));return result
    }
    fun plain(text:String)=parse(text).joinToString(""){it.text}
}
