package com.printium.consign.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable fun PremiumIcon(name:String,color:Color,modifier:Modifier=Modifier.size(26.dp)){
    Canvas(modifier){
        val u=size.minDimension/24f;val ox=(size.width-24*u)/2;val oy=(size.height-24*u)/2
        fun p(x:Float,y:Float)=Offset(ox+x*u,oy+y*u)
        fun line(vararg xy:Float){
            val path=Path().apply{moveTo(p(xy[0],xy[1]).x,p(xy[0],xy[1]).y);for(i in 2 until xy.size step 2)lineTo(p(xy[i],xy[i+1]).x,p(xy[i],xy[i+1]).y)}
            drawPath(path,color,style=Stroke(1.8f*u,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        fun rect(x:Float,y:Float,w:Float,h:Float)=drawRect(color,p(x,y),Size(w*u,h*u),style=Stroke(1.8f*u))
        fun circle(x:Float,y:Float,r:Float)=drawCircle(color,r*u,p(x,y),style=Stroke(1.8f*u))
        when(name){
            "home"->{line(3f,11f,12f,3f,21f,11f,19f,11f,19f,21f,5f,21f,5f,11f);line(10f,21f,10f,15f,14f,15f,14f,21f)}
            "catalog"->{rect(5f,8f,14f,13f);line(9f,8f,9f,5f,12f,3f,15f,5f,15f,8f);line(9f,14f,9f,18f);line(12f,14f,12f,18f);line(15f,14f,15f,18f)}
            "inventory","products"->{line(3f,7f,12f,2f,21f,7f,21f,17f,12f,22f,3f,17f,3f,7f,12f,12f,21f,7f);line(12f,12f,12f,22f)}
            "partners"->{circle(12f,7f,3f);circle(5f,10f,2f);circle(19f,10f,2f);line(6f,21f,6f,16f,9f,13f,15f,13f,18f,16f,18f,21f,6f,21f);line(2f,18f,2f,15f,5f,14f);line(22f,18f,22f,15f,19f,14f)}
            "stands"->{line(3f,9f,5f,3f,19f,3f,21f,9f,21f,11f,3f,11f,3f,9f);line(6f,11f,6f,21f,18f,21f,18f,11f);rect(10f,15f,4f,6f)}
            "settlement","agenda"->{rect(3f,5f,18f,16f);line(3f,10f,21f,10f);line(8f,3f,8f,7f);line(16f,3f,16f,7f);line(8f,15f,11f,18f,17f,13f)}
            "sales"->{line(2f,4f,5f,4f,8f,16f,19f,16f,22f,8f,6f,8f);circle(10f,20f,1.5f);circle(18f,20f,1.5f)}
            "rotation"->{line(4f,9f,6f,5f,10f,3f,15f,3f,20f,7f,20f,3f);line(20f,7f,16f,7f);line(20f,15f,18f,19f,14f,21f,9f,21f,4f,17f,4f,21f);line(4f,17f,8f,17f)}
            "reports"->{line(3f,3f,3f,21f,22f,21f);rect(7f,13f,3f,5f);rect(12f,9f,3f,9f);rect(17f,4f,3f,14f)}
            "dashboard"->{drawArc(color,180f,180f,false,p(3f,4f),Size(18*u,18*u),style=Stroke(1.8f*u));line(12f,13f,17f,8f);circle(12f,13f,1f)}
            "backup"->{line(4f,14f,2f,11f,3f,7f,7f,6f,10f,3f,15f,4f,18f,7f,21f,8f,22f,12f,20f,14f);rect(8f,14f,8f,8f);line(10f,14f,10f,11f,14f,11f,14f,14f)}
            "restore"->{drawOval(color,p(3f,3f),Size(14*u,5*u),style=Stroke(1.8f*u));line(3f,5.5f,3f,18f,6f,21f,12f,21f);line(17f,5.5f,17f,11f);line(3f,12f,7f,14f,13f,14f);drawArc(color,0f,290f,false,p(13f,12f),Size(9*u,9*u),style=Stroke(1.8f*u));line(22f,12f,22f,16f,18f,16f)}
            "settings"->{circle(12f,12f,7f);circle(12f,12f,3f);for(i in 0..7){val a=i*Math.PI/4;val x=kotlin.math.cos(a).toFloat();val y=kotlin.math.sin(a).toFloat();line(12+7*x,12+7*y,12+10*x,12+10*y)}}
            "delivery"->{rect(2f,5f,12f,12f);line(14f,9f,19f,9f,22f,13f,22f,17f,14f,17f);circle(7f,19f,2f);circle(18f,19f,2f)}
            else->line(9f,5f,16f,12f,9f,19f)
        }
    }
}
