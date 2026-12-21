package org.omnideck.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.gestures.scrollable
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun Spotlight(games:List<Game>,selected:Game,searching:Boolean,select:(Game)->Unit,info:(Game)->Unit,play:(Game)->Unit,logo:(Game)->String?={null},facts:(Game)->List<String> = { emptyList() },about:(Game)->String? = { null }){
    val start=remember{games.indexOfFirst{it.id==selected.id}.coerceAtLeast(0)}
    val pager=rememberPagerState(initialPage=start){games.size}
    val scope=rememberCoroutineScope()
    val focus=remember{FocusRequester()}
    val current=games[pager.currentPage.coerceIn(games.indices)]
    LaunchedEffect(current.id){select(current)}
    LaunchedEffect(searching){if(!searching){withFrameNanos{};runCatching{focus.requestFocus()}}}
    val shape=RoundedCornerShape(22.dp)
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom=8.dp).clip(shape)
        .scrollable(androidx.compose.foundation.gestures.rememberScrollableState{0f},androidx.compose.foundation.gestures.Orientation.Vertical)){
        if(coverLevel>0)Cover(current,Modifier.matchParentSize().blur(36.dp).alpha(.22f))
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Ink,Ink.copy(.4f),systemColor(current.system).copy(.16f)))))
        val landscape=maxWidth>maxHeight
        val short=maxHeight<180.dp
        val area=if(landscape)maxWidth*.62f else maxWidth
        val space=if(landscape)maxHeight else (maxHeight-102.dp).coerceAtLeast(60.dp)
        val width=minOf(area*.52f,space*.74f)
        Column(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter)
            .width(if(landscape)maxWidth*.38f else maxWidth).padding(horizontal=if(landscape)22.dp else 12.dp,vertical=10.dp),
            verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text(systems.getValue(current.system).uppercase()+"    /    "+(pager.currentPage+1)+" de "+games.size,
                color=Cyan,fontSize=12.sp,fontWeight=FontWeight.Bold,maxLines=1)
            val mark=logo(current)
            if(mark!=null)AsyncImage(mark,current.title,Modifier.heightIn(max=if(landscape && !short)110.dp else 44.dp).widthIn(max=400.dp),contentScale=ContentScale.Fit,alignment=Alignment.CenterStart)
            else Text(current.title,color=Ice,fontWeight=FontWeight.ExtraBold,fontSize=if(landscape && !short)28.sp else 19.sp,
                lineHeight=if(landscape && !short)32.sp else 22.sp,maxLines=if(landscape && !short)3 else 1,overflow=TextOverflow.Ellipsis)
            if(landscape && !short)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(current.favorite)Text("★",color=Gold,fontSize=14.sp)
                if(current.demo>=0)Text(current.kind,color=Muted,fontSize=14.sp) else EngineMark(current,28.dp)
            }
            if(landscape && !short){
                val chips=facts(current)
                if(chips.isNotEmpty()){
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                        for(f in chips)Text(f,Modifier.background(Ink.copy(.5f),RoundedCornerShape(50)).padding(horizontal=12.dp,vertical=6.dp),color=Ice,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                    }
                }
                about(current)?.let{Text(it,color=Muted,fontSize=13.sp,lineHeight=19.sp,maxLines=5,overflow=TextOverflow.Ellipsis)}
            }
            if(!short)Command(Ic.PlayArrow,"Jugar",compact=true){play(current)}
        }
        HorizontalPager(state=pager,pageSize=PageSize.Fixed(width),pageSpacing=9.dp,
            contentPadding=PaddingValues(horizontal=(area-width)/2),key={games[it].id},
            modifier=Modifier.align(Alignment.TopEnd).width(area).height(space).focusRequester(focus)
                .onPreviewKeyEvent { event->
                    if(event.type!=KeyEventType.KeyDown)false else when(event.key){
                        Key.DirectionLeft,Key.DirectionRight->{
                            val target=(pager.targetPage+if(event.key==Key.DirectionLeft)-1 else 1).coerceIn(games.indices)
                            scope.launch{pager.animateScrollToPage(target)}
                            true
                        }
                        Key.Enter,Key.DirectionCenter,Key.ButtonA->{play(current);true}
                        else->false
                    }
                }.focusable()){
            val game=games[it]
            val proximity=1f-abs(pager.currentPage-it+pager.currentPageOffsetFraction).coerceIn(0f,1f)
            val card=RoundedCornerShape(16.dp)
            Box(Modifier.fillMaxWidth().height(minOf(width*1.43f,space*.97f)).graphicsLayer{
                scaleX=.84f+.16f*proximity;scaleY=scaleX;alpha=.48f+.52f*proximity
            }.clip(card).border(2.dp,Cyan.copy(alpha=proximity),card).focusProperties{canFocus=false}
                .combinedClickable(onLongClick={info(game)}){if(game.id==current.id)play(game) else scope.launch{pager.animateScrollToPage(it)}}){
                Cover(game,Modifier.matchParentSize())
                if(game.favorite)Icon(Ic.Star,"Favorito",Modifier.padding(10.dp).size(25.dp),tint=Gold)
            }
        }
    }
}

