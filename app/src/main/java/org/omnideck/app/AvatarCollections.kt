package org.omnideck.app

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val site="https://pfps.gg"
private val collectionLink=Regex("""<a\s+href="(/collection/[a-zA-Z0-9-]+)"[^>]*\saria-label="([^"]+)"""")
private val imageLink=Regex("""<img\b[^>]*\bsrc="(https://cdn\.pfps\.gg/pfps/[^"?\s]+\.(?:gif|png|jpe?g|webp))"""",RegexOption.IGNORE_CASE)
private val avatarUrl=Regex("""https://cdn\.pfps\.gg/pfps/[a-zA-Z0-9._%+-]+\.(?:gif|png|jpe?g|webp)""",RegexOption.IGNORE_CASE)
private data class AvatarCollection(val path:String,val title:String)

private fun <T> readUrl(url:String,read:(InputStream)->T):T {
    var target=URL(url)
    repeat(3){
        val connection=(target.openConnection() as HttpURLConnection).apply{
            connectTimeout=8000
            readTimeout=10000
            instanceFollowRedirects=false
            setRequestProperty("User-Agent","OmniDeck/0.9.4")
        }
        try{
            val status=connection.responseCode
            if(status==200)return connection.inputStream.use(read)
            check(status in listOf(301,302,303,307,308) && target.host=="pfps.gg"){"HTTP $status"}
            val location=connection.getHeaderField("Location") ?: error("Sin destino")
            target=URL(target,location)
            check(target.protocol=="https" && target.host=="pfps.gg" && target.userInfo==null &&
                target.port in listOf(-1,443)){"Destino inválido"}
        }finally{connection.disconnect()}
    }
    error("Demasiadas redirecciones")
}

internal fun useAvatarUrl(url:String,read:(InputStream)->Unit){
    require(avatarUrl.matches(url))
    readUrl(url,read)
}

private suspend fun html(path:String)=withContext(Dispatchers.IO){
    readUrl(site+path){input->
        val buffer=ByteArray(8192)
        val out=java.io.ByteArrayOutputStream()
        while(true){
            val n=input.read(buffer)
            if(n<0)break
            require(out.size()+n<=2_000_000)
            out.write(buffer,0,n)
        }
        out.toString(Charsets.UTF_8.name())
    }
}

@Composable private fun animatedAvatarLoader():ImageLoader{
    val context=LocalContext.current.applicationContext
    return remember(context){
        sharedAvatarLoader ?: ImageLoader.Builder(context).components{
            if(Build.VERSION.SDK_INT>=28)add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build().also{sharedAvatarLoader=it}
    }
}

private var sharedAvatarLoader:ImageLoader?=null

@Composable internal fun AnimatedAvatarImage(data:Any,modifier:Modifier,scale:ContentScale=ContentScale.Crop){
    AsyncImage(data,"Imagen de perfil",animatedAvatarLoader(),modifier,contentScale=scale)
}

@Composable internal fun AvatarCollections(model:LibraryModel,close:()->Unit){
    val rows=remember{mutableStateListOf<AvatarCollection>()}
    val list=rememberLazyListState()
    val scope=rememberCoroutineScope()
    val loader=animatedAvatarLoader()
    var nextPage by remember{mutableIntStateOf(1)}
    var visible by remember{mutableIntStateOf(4)}
    var end by remember{mutableStateOf(false)}
    var loading by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    var retry by remember{mutableIntStateOf(0)}
    var saving by remember{mutableStateOf(false)}
    var saveError by remember{mutableStateOf(false)}
    var query by remember{mutableStateOf("")}
    val search=query.trim()
    var searchImages by remember(search){mutableStateOf<List<String>?>(null)}
    var searchFailed by remember(search){mutableStateOf(false)}
    var searchRetry by remember(search){mutableIntStateOf(0)}
    val nearEnd by remember(rows.size,visible){
        derivedStateOf{(list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1)>=minOf(visible,rows.size)-1}
    }
    LaunchedEffect(visible,retry,nextPage,search.isEmpty()){
        if(search.isNotEmpty() || end || rows.size>=visible)return@LaunchedEffect
        failed=false
        loading=true
        try{
            val content=html("/collections?page=$nextPage")
            val batch=collectionLink.findAll(content).map{
                val title=android.text.Html.fromHtml(it.groupValues[2],0).toString().trim()
                AvatarCollection(it.groupValues[1],title.ifBlank{"Colección"})
            }.distinctBy{it.path}.toList()
            if(batch.isEmpty() && rows.isEmpty())error("Sin colecciones")
            val fresh=batch.filter{entry->rows.none{it.path==entry.path}}
            rows.addAll(fresh)
            end=fresh.isEmpty()
            nextPage++
        }catch(e:CancellationException){throw e}
        catch(_:Exception){failed=true}
        finally{loading=false}
    }
    LaunchedEffect(nearEnd,rows.size,loading,failed,visible,search.isEmpty()){
        if(search.isEmpty() && nearEnd && !loading && !failed && visible<=rows.size &&
            (!end || visible<rows.size))visible+=4
    }
    LaunchedEffect(search,searchRetry){
        list.scrollToItem(0)
        if(search.isEmpty())return@LaunchedEffect
        searchFailed=false
        searchImages=null
        try{
            delay(300)
            searchImages=avatarImages(html("/search?q="+URLEncoder.encode(search,"UTF-8")))
        }catch(e:CancellationException){throw e}
        catch(_:Exception){searchFailed=true}
    }
    fun choose(url:String){
        if(saving)return
        saving=true
        saveError=false
        scope.launch{
            try{model.setOnlineAvatar(url);close()}
            catch(e:CancellationException){throw e}
            catch(_:Exception){saveError=true}
            finally{saving=false}
        }
    }
    Dialog(onDismissRequest={if(!saving)close()},properties=DialogProperties(usePlatformDefaultWidth=false)){
        Column(Modifier.fillMaxWidth(.94f).widthIn(max=800.dp).heightIn(max=520.dp)
            .background(Panel,RoundedCornerShape(22.dp)).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Text("Imagen de perfil",Modifier.weight(1f),color=Ice,fontSize=21.sp,fontWeight=FontWeight.Bold)
                Tool(Ic.Close,"Cerrar",size=36){if(!saving)close()}
            }
            OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),
                enabled=!saving,singleLine=true,label={Text("Buscar imágenes")},
                leadingIcon={Icon(Ic.Search,null)},keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
                trailingIcon={if(query.isNotEmpty())IconButton(onClick={query=""}){Icon(Ic.Close,"Borrar búsqueda")}})
            Text("Colecciones de pfps.gg",color=Muted,fontSize=13.sp)
            if(saving)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(saveError)Text("No se pudo guardar esa imagen.",color=Gold)
            LazyColumn(Modifier.weight(1f,fill=false).fillMaxWidth(),state=list,
                verticalArrangement=Arrangement.spacedBy(14.dp)){
                if(search.isEmpty()){
                    items(rows.take(visible),key={it.path}){collection->
                        AvatarCollectionRow(collection,loader,saving,::choose)
                    }
                    if(loading)item{CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)}
                    if(failed)item{TextButton(onClick={retry++}){Text("Reintentar colecciones")}}
                    if(!loading && !failed && (!end || visible<rows.size))item{
                        TextButton(onClick={visible+=4}){Text("Ver más colecciones")}
                    }
                }else{
                    val found=searchImages
                    when{
                        searchFailed->item{TextButton(onClick={searchRetry++}){Text("Reintentar búsqueda")}}
                        found==null->item{CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)}
                        found.isEmpty()->item{Text("No encontramos imágenes para «$search».",color=Muted)}
                        else->items(found.chunked(4),key={it.first()}){group->
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                for(url in group)key(url){
                                    AvatarTile(url,loader,saving,::choose,Modifier.weight(1f))
                                }
                                repeat(4-group.size){Spacer(Modifier.weight(1f))}
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun AvatarCollectionRow(collection:AvatarCollection,loader:ImageLoader,
    saving:Boolean,choose:(String)->Unit){
    var avatars by remember(collection.path){mutableStateOf<List<String>?>(null)}
    var failed by remember(collection.path){mutableStateOf(false)}
    var retry by remember(collection.path){mutableIntStateOf(0)}
    LaunchedEffect(collection.path,retry){
        failed=false
        try{
            avatars=avatarImages(html(collection.path))
        }catch(e:CancellationException){throw e}
        catch(_:Exception){failed=true}
    }
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(collection.title,color=Ice,fontWeight=FontWeight.Bold)
        val items=avatars
        when{
            failed->TextButton(onClick={retry++}){Text("Reintentar")}
            items==null->CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
            items.isEmpty()->Text("Colección sin imágenes disponibles",color=Muted,fontSize=12.sp)
            else->LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                items(items,key={it}){url->
                    AvatarTile(url,loader,saving,choose,Modifier.width(76.dp))
                }
            }
        }
    }
}


private fun avatarImages(content:String)=imageLink.findAll(content).map{it.groupValues[1]}
    .filter{avatarUrl.matches(it)}.distinct().toList()

@Composable private fun AvatarTile(url:String,loader:ImageLoader,saving:Boolean,
    choose:(String)->Unit,modifier:Modifier){
    var ready by remember(url){mutableStateOf(false)}
    var error by remember(url){mutableStateOf(false)}
    val shape=RoundedCornerShape(12.dp)
    val tile=modifier.aspectRatio(1f).clip(shape).background(Glass).border(1.dp,Stroke,shape)
    Box(if(ready && !saving)tile.action(shape){choose(url)} else tile,contentAlignment=Alignment.Center){
        AsyncImage(url,"Elegir imagen",loader,Modifier.fillMaxSize(),contentScale=ContentScale.Crop,
            onSuccess={ready=true},onError={error=true})
        if(error)Icon(Ic.BrokenImage,"No disponible",tint=Muted)
        else if(!ready)CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)
        if(url.endsWith(".gif",true))Text("GIF",Modifier.align(Alignment.BottomEnd).background(Ink).padding(3.dp),
            color=Ice,fontSize=9.sp)
    }
}
