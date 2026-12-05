package com.printium.consign.ui
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.*
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class BackupViewModel(private val repo:BackupRepository,private val gate:MaintenanceCoordinator):ViewModel(){
    private val mutable=MutableStateFlow(BackupState(recoveryRequired=gate.recoveryRequired,lastVerified=repo.lastVerified()))
    val state=mutable.asStateFlow()
    private var staged:StagedRestore?=null
    private var safety:SafetyBackup?=null
    private fun run(stage:String,secret:CharArray?=null,block:suspend()->Unit){
        if(mutable.value.busy){secret?.fill('\u0000');return}
        mutable.update{it.copy(busy=true,stage=stage,message=null)}
        viewModelScope.launch{
            try{block()}catch(e:CancellationException){throw e}catch(_:Exception){mutable.update{it.copy(message="Operação não concluída. Confira a senha, o arquivo, o espaço e eventuais intenções pendentes. Não presuma que um arquivo parcial seja válido.")}}
            finally{secret?.fill('\u0000');mutable.update{it.copy(busy=false,stage="Pronto",recoveryRequired=gate.recoveryRequired,lastVerified=repo.lastVerified())}}
        }
    }
    fun export(uri:Uri,password:CharArray)=run("Capturando, criptografando e verificando",password){
        val r=repo.export(uri,password);mutable.update{it.copy(receipt=r,message=if(r.verified)"Backup criptografado e cópia verificada." else "Gravado; cópia não verificada. Verifique o arquivo antes de confiar nele.")}
    }
    fun verify(uri:Uri,password:CharArray)=run("Autenticando e validando arquivo",password){
        val r=repo.verify(uri,password);mutable.update{it.copy(receipt=r,message="Arquivo autenticado e validado em banco temporário.")}
    }
    fun inspect(uri:Uri,password:CharArray,done:()->Unit)=run("Validando backup e preparando revisão",password){
        staged?.let{repo.discard(it)};staged=null;safety=null;mutable.update{it.copy(review=null,safetyVerified=false)}
        val s=repo.inspect(uri,password);staged=s;mutable.update{it.copy(review=s.review)};done()
    }
    fun safety(uri:Uri,password:CharArray)=run("Criando backup de segurança",password){
        val s=requireNotNull(staged);safety=null;mutable.update{it.copy(safetyVerified=false)}
        val b=repo.safety(s,uri,password);safety=b;mutable.update{it.copy(safetyVerified=true,receipt=b.receipt,message="Backup de segurança verificado.")}
    }
    fun restore(confirm:String,done:()->Unit)=run("Restaurando e verificando dados"){
        val s=requireNotNull(staged);val b=requireNotNull(safety)
        require(repo.restore(s,b,confirm));staged=null;safety=null;mutable.update{it.copy(review=null,safetyVerified=false,message="Restauração verificada.")};done()
    }
    fun discard(done:()->Unit)=run("Limpando arquivos temporários"){
        staged?.let{repo.discard(it)};staged=null;safety=null;mutable.update{it.copy(review=null,safetyVerified=false)};done()
    }
}
