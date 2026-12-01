package com.example.catris

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import android.os.Handler
import android.os.Looper
import kotlin.math.min
import kotlin.random.Random

class MainActivity : Activity() {
    private lateinit var game: CatrisView
    private lateinit var scoreText: TextView
    private lateinit var bestText: TextView
    private val prefs by lazy { getSharedPreferences("catris", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(250, 231, 245)
        window.navigationBarColor = Color.rgb(250, 231, 245)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(10))
            setBackgroundColor(Color.rgb(250, 231, 245))
        }
        val title = TextView(this).apply {
            text = "🐱 CATris 🐾"; textSize = 30f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(184, 99, 158)); typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title, LinearLayout.LayoutParams(-1, dp(44)))
        val subtitle = TextView(this).apply {
            text = "Vang de katten en maak volle rijen!"; textSize = 13f
            gravity = Gravity.CENTER; setTextColor(Color.rgb(108, 80, 119))
        }
        root.addView(subtitle, LinearLayout.LayoutParams(-1, dp(28)))
        val scoreRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        scoreText = makePill("⭐ Score 0")
        bestText = makePill("🏆 ${prefs.getInt("best",0)}")
        scoreRow.addView(scoreText); scoreRow.addView(bestText)
        root.addView(scoreRow, LinearLayout.LayoutParams(-1, dp(45)))
        game = CatrisView(this, prefs.getInt("best",0)) { score, best ->
            scoreText.text = "⭐ Score $score"; bestText.text = "🏆 $best"
        }
        root.addView(game, LinearLayout.LayoutParams(dp(300), 0, 1f).apply {
            gravity = Gravity.CENTER
            topMargin = dp(4); bottomMargin = dp(6)
        })
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        fun control(label: String, action: () -> Unit, hold: Boolean = false) {
            val b = Button(this).apply {
                text = label; textSize = 19f; setTextColor(Color.rgb(137, 92, 156))
                background = rounded(Color.WHITE, dp(15))
                isAllCaps = false; setPadding(dp(1),0,dp(1),0)
            }
            val lp = LinearLayout.LayoutParams(0, dp(58), 1f).apply { setMargins(dp(3),0,dp(3),0) }
            controls.addView(b, lp)
            if (hold) {
                val handler = Handler(Looper.getMainLooper())
                var repeating = false
                val repeat = object : Runnable { override fun run() { if (repeating) { action(); handler.postDelayed(this, 75) } } }
                b.setOnTouchListener { _, e ->
                    when(e.action) {
                        MotionEvent.ACTION_DOWN -> { repeating=true; action(); handler.postDelayed(repeat, 250); true }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { repeating=false; handler.removeCallbacks(repeat); true }
                        else -> true
                    }
                }
            } else b.setOnClickListener { action() }
        }
        control("⬅", { game.move(-1) }, true)
        control("🔄", { game.rotate() })
        control("➡", { game.move(1) }, true)
        control("⬇", { game.softDrop() }, true)
        control("🐾", { game.hardDrop() })
        root.addView(controls, LinearLayout.LayoutParams(-1, dp(65)))
        val start = Button(this).apply {
            text = "START / OPNIEUW"; textSize = 16f; setTextColor(Color.WHITE)
            background = rounded(Color.rgb(215, 125, 183), dp(18)); isAllCaps = false
            setOnClickListener { game.start() }
        }
        root.addView(start, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin=dp(5) })
        val note = TextView(this).apply {
            text = "Knoppen ingedrukt houden = doorbewegen"; textSize=11f; gravity=Gravity.CENTER
            setTextColor(Color.rgb(120, 94, 131))
        }
        root.addView(note, LinearLayout.LayoutParams(-1, dp(24)))
        setContentView(root)
    }
    private fun makePill(text: String) = TextView(this).apply {
        this.text=text; textSize=15f; typeface=Typeface.DEFAULT_BOLD; gravity=Gravity.CENTER
        setTextColor(Color.rgb(91,67,103)); background=rounded(Color.WHITE, dp(18))
        setPadding(dp(12),dp(6),dp(12),dp(6)); val lp=LinearLayout.LayoutParams(-2,-2);lp.setMargins(dp(5),0,dp(5),0)
    }
    private fun rounded(color:Int, radius:Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply { setColor(color); cornerRadius=radius.toFloat() }
    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
}

class CatrisView(context: Context, initialBest: Int, val changed: (Int,Int)->Unit) : View(context) {
    private val cols=10; private val rows=20
    private val board=Array(rows){ arrayOfNulls<Block>(cols) }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val colors = intArrayOf(0xFFF5A66F.toInt(),0xFFA99ADF.toInt(),0xFF83C9BB.toInt(),0xFFF28BB7.toInt(),0xFFE8C66D.toInt(),0xFF7DA9E8.toInt(),0xFFD78C9C.toInt())
    private val faces = arrayOf("🐱","🐈","😺","😼","🐾","😻","🐈‍⬛")
    private val shapes = arrayOf(
        arrayOf(intArrayOf(1,1,1,1)),
        arrayOf(intArrayOf(1,1),intArrayOf(1,1)),
        arrayOf(intArrayOf(0,1,0),intArrayOf(1,1,1)),
        arrayOf(intArrayOf(1,0,0),intArrayOf(1,1,1)),
        arrayOf(intArrayOf(0,0,1),intArrayOf(1,1,1)),
        arrayOf(intArrayOf(1,1,0),intArrayOf(0,1,1)),
        arrayOf(intArrayOf(0,1,1),intArrayOf(1,1,0))
    )
    data class Block(val color:Int,val face:String)
    data class Piece(var matrix:Array<IntArray>,var x:Int,var y:Int,val color:Int,val face:String)
    private var piece=spawn()
    private var score=0
    private var best=initialBest
    private var active=false
    private var over=false
    private var cell=30f
    private var tick=0L
    private val handler=Handler(Looper.getMainLooper())
    private val loop=object:Runnable { override fun run(){ if(active&&!over){ if(!fits(piece,0,1)) lockPiece() else piece.y++; invalidate(); handler.postDelayed(this, speed()) } } }
    init { setLayerType(View.LAYER_TYPE_SOFTWARE,null); setOnTouchListener { _,e -> if(e.action==MotionEvent.ACTION_UP){ if(!active)start(); else rotate(); true } else true } }
    fun start(){ for(y in 0 until rows) for(x in 0 until cols) board[y][x]=null;score=0;over=false;active=true;piece=spawn();changed(score,best);handler.removeCallbacks(loop);handler.post(loop);invalidate() }
    fun move(dx:Int){if(active&&!over&&fits(piece,dx,0)){piece.x+=dx;invalidate()}}
    fun rotate(){if(active&&!over){val m=Array(piece.matrix[0].size){i->IntArray(piece.matrix.size){j->piece.matrix[piece.matrix.size-1-j][i]}};for(k in intArrayOf(0,-1,1,-2,2)){if(fits(piece,k,0,m)){piece.matrix=m;piece.x+=k;break}};invalidate()}}
    fun softDrop(){if(active&&!over){if(fits(piece,0,1))piece.y++ else lockPiece();invalidate()}}
    fun hardDrop(){if(active&&!over){while(fits(piece,0,1))piece.y++;lockPiece();invalidate()}}
    private fun speed()=(540L-score/6).coerceAtLeast(95)
    private fun spawn():Piece { val i=Random.nextInt(shapes.size);val m=shapes[i].map{it.copyOf()}.toTypedArray();return Piece(m,(cols-m[0].size)/2,0,colors[i],faces[i]) }
    private fun fits(p:Piece,dx:Int,dy:Int,m:Array<IntArray> = p.matrix):Boolean {for(y in m.indices)for(x in m[y].indices)if(m[y][x]!=0){val xx=p.x+x+dx;val yy=p.y+y+dy;if(xx<0||xx>=cols||yy>=rows||(yy>=0&&board[yy][xx]!=null))return false};return true}
    private fun lockPiece(){for(y in piece.matrix.indices)for(x in piece.matrix[y].indices)if(piece.matrix[y][x]!=0){val yy=piece.y+y;if(yy<0){finish();return};board[yy][piece.x+x]=Block(piece.color,piece.face)}
        var cleared=0;var y=rows-1;while(y>=0){if(board[y].all{it!=null}){for(k in y downTo 1)board[k]=board[k-1].copyOf();board[0]=arrayOfNulls(cols);cleared++;}else y--}
        if(cleared>0){score+=intArrayOf(0,100,300,500,800)[cleared.coerceAtMost(4)];best=maxOf(best,score);context.getSharedPreferences("catris",Context.MODE_PRIVATE).edit().putInt("best",best).apply();changed(score,best)}
        piece=spawn();if(!fits(piece,0,0))finish()
    }
    private fun finish(){over=true;active=false;handler.removeCallbacks(loop);best=maxOf(best,score);context.getSharedPreferences("catris",Context.MODE_PRIVATE).edit().putInt("best",best).apply();changed(score,best)}
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);cell=min(width/cols.toFloat(),height/rows.toFloat());val ox=(width-cell*cols)/2;val oy=(height-cell*rows)/2
        canvas.drawColor(0xFFE9DDF4.toInt());paint.color=0xFFD7C6E7.toInt();paint.style=Paint.Style.STROKE;paint.strokeWidth=1f
        for(y in 0 until rows)for(x in 0 until cols){val r=RectF(ox+x*cell,oy+y*cell,ox+(x+1)*cell,oy+(y+1)*cell);canvas.drawRect(r,paint);board[y][x]?.let{drawBlock(canvas,r,it.color,it.face)}}
        if(active&&!over){var gy=piece.y;while(fits(piece,0,gy-piece.y+1))gy++;for(y in piece.matrix.indices)for(x in piece.matrix[y].indices)if(piece.matrix[y][x]!=0){val r=RectF(ox+(piece.x+x)*cell+2,oy+(gy+y)*cell+2,ox+(piece.x+x+1)*cell-2,oy+(gy+y+1)*cell-2);paint.color=piece.color;paint.alpha=55;canvas.drawRoundRect(r,cell*.18f,cell*.18f,paint);paint.alpha=255}
            for(y in piece.matrix.indices)for(x in piece.matrix[y].indices)if(piece.matrix[y][x]!=0){val r=RectF(ox+(piece.x+x)*cell+2,oy+(piece.y+y)*cell+2,ox+(piece.x+x+1)*cell-2,oy+(piece.y+y+1)*cell-2);drawBlock(canvas,r,piece.color,piece.face)}
        }
        if(!active){paint.style=Paint.Style.FILL;paint.color=0xDDFCF4FA.toInt();canvas.drawRect(ox,oy,ox+cols*cell,oy+rows*cell,paint);paint.color=0xFFB968A1.toInt();paint.textAlign=Paint.Align.CENTER;paint.typeface=Typeface.DEFAULT_BOLD;paint.textSize=cell*1.15f;canvas.drawText(if(over)"GAME OVER 😿" else "START CATris 😻",width/2f,height/2f,paint);paint.textSize=cell*.45f;canvas.drawText(if(over)"Tik START om opnieuw te spelen" else "Tik START en speel!",width/2f,height/2f+cell*1.6f,paint)}
    }
    private fun drawBlock(canvas:Canvas,r:RectF,c:Int,face:String){paint.style=Paint.Style.FILL;paint.color=c;canvas.drawRoundRect(r,cell*.2f,cell*.2f,paint);paint.color=0x55FFFFFF;canvas.drawRoundRect(RectF(r.left+3,r.top+3,r.right-3,r.top+cell*.18f),cell*.07f,cell*.07f,paint);paint.color=Color.WHITE;paint.textAlign=Paint.Align.CENTER;paint.textSize=cell*.62f;paint.typeface=Typeface.DEFAULT;canvas.drawText(face,r.centerX(),r.centerY()+cell*.22f,paint)}
}
