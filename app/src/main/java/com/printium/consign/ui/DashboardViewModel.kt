package com.printium.consign.ui
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.*
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
class DashboardViewModel(private val core:CoreRepository,private val reads:ReportReadRepository,private val csv:ReportCsvWriter,private val pdf:ReportPdfWriter):ViewModel(){
    private val mutable=MutableStateFlow(DashboardState(filter=reads.defaultFilter()))
    val state=mutable.asStateFlow()
    private var job:Job?=null
    init{load()}
    private fun read(block:suspend()->Unit){
        if(mutable.value.busy)return
        job?.cancel();mutable.update{it.copy(loading=true,message=null)}
        job=viewModelScope.launch{
            try{core.initialize();block()}catch(e:CancellationException){throw e}catch(_:Exception){mutable.update{it.copy(message="Dados indisponíveis ou inconsistentes. Reduza a janela e tente novamente.")}}finally{mutable.update{it.copy(loading=false)}}
        }
    }
    fun load(filter:ReportFilter?=null)=read{val f=filter?:mutable.value.filter?:reads.defaultFilter();val d=reads.dashboard(f);mutable.update{it.copy(filter=f,dashboard=d,report=null)}}
    fun preset(days:Int,today:Boolean)=load((mutable.value.filter?:reads.defaultFilter()).copy(window=reads.defaultFilter(days,today).window))
    fun report(kind:String,f:ReportFilter,public:Boolean,done:()->Unit)=read{
        val r=reads.report(kind,f,public);mutable.update{it.copy(report=r)};done()
    }
    fun export(r:ReportSnapshot,uri:Uri,format:String){
        if(mutable.value.busy)return
        mutable.update{it.copy(busy=true,message=null)}
        viewModelScope.launch{
            try{when(format){"pdf"->pdf.export(r,uri);"csv"->csv.export(r,uri);else->error("Format")};mutable.update{it.copy(message="Arquivo gravado no destino escolhido.")}}
            catch(e:CancellationException){throw e}catch(_:Exception){mutable.update{it.copy(message="Não foi possível concluir a exportação. Verifique e remova eventual arquivo parcial.")}}
            finally{mutable.update{it.copy(busy=false)}}
        }
    }
}
