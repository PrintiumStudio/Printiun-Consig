package com.printium.consign

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import com.printium.consign.data.Merchant
import com.printium.consign.data.Stand
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.printium.consign.ui.*
import com.printium.consign.data.CoreRepository
import com.printium.consign.domain.XmlInventoryMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState:Bundle?) {
        setTheme(R.style.Theme_PrintiumConsign)
        super.onCreate(savedInstanceState);enableEdgeToEdge()
        val app=application as ConsignApplication
        val factory=object:ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T:ViewModel> create(modelClass:Class<T>):T=when(modelClass){
                XmlImportViewModel::class.java->XmlImportViewModel(app.repository,app.xmlImport) as T
                CoreViewModel::class.java->CoreViewModel(app.repository) as T
                CatalogViewModel::class.java->CatalogViewModel(app.repository,app.catalog,app.photos) as T
                OperationsViewModel::class.java->OperationsViewModel(app.repository,app.operations) as T
                FinanceViewModel::class.java->FinanceViewModel(app.repository,app.finance,app.financeJournal,app.receiptWriter) as T
                PlanningViewModel::class.java->PlanningViewModel(app.repository,app.planning,app.planningJournal) as T
                DashboardViewModel::class.java->DashboardViewModel(app.repository,app.reports,app.reportCsv,app.reportPdf) as T
                BackupViewModel::class.java->BackupViewModel(app.backup,app.maintenance) as T
                else->error("Unknown ViewModel")
            }
        }
        setContent {
            PrintiumTheme {
                var startup by remember{mutableStateOf<Boolean?>(null)}
                var startupAttempt by remember{mutableIntStateOf(0)}
                LaunchedEffect(startupAttempt){startup=app.ensureStartup()}
                if(startup!=true){
                    SideEffect{
                        val bars=androidx.core.view.WindowCompat.getInsetsController(window,window.decorView)
                        bars.isAppearanceLightStatusBars=startup==false
                        bars.isAppearanceLightNavigationBars=startup==false
                    }
                    if(startup==false){
                        DisposableEffect(Unit){window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);onDispose{window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)}}
                        RecoveryScreen(app.backup){startup=null;startupAttempt++}
                    }else ConsigniumStartup()
                    return@PrintiumTheme
                }
                val dashboard:DashboardViewModel=viewModel(factory=factory)
                val homeDashboard:DashboardViewModel=viewModel(key="premium-home",factory=factory)
                val hs by homeDashboard.state.collectAsStateWithLifecycle()
                val backup:BackupViewModel=viewModel(factory=factory)
                val ds by dashboard.state.collectAsStateWithLifecycle()
                val bs by backup.state.collectAsStateWithLifecycle()
                val core:CoreViewModel=viewModel(factory=factory)
                val model:CatalogViewModel=viewModel(factory=factory)
                val operations:OperationsViewModel=viewModel(factory=factory)
                val finance:FinanceViewModel=viewModel(factory=factory)
                val planning:PlanningViewModel=viewModel(factory=factory)
                val xml:XmlImportViewModel=viewModel(factory=factory)
                val xs by xml.state.collectAsStateWithLifecycle()
                val ps by planning.state.collectAsStateWithLifecycle()
                val fs by finance.state.collectAsStateWithLifecycle()
                val os by operations.state.collectAsStateWithLifecycle()
                val state by model.state.collectAsStateWithLifecycle()
                var route by rememberSaveable{mutableStateOf("home")}
                var xmlReturn by rememberSaveable{mutableStateOf("catalog")}
                fun openXml(mode:XmlInventoryMode,stand:String?=null,visit:String?=null){
                    if(xs.busy||state.busy||os.busy||fs.busy||ps.busy||ds.busy||bs.busy||bs.recoveryRequired)return
                    xmlReturn=route;xml.begin(mode,stand,visit);route="xmlImport"
                }
                fun xmlBack(){if(!xs.busy){xml.discard();route=xmlReturn}}
                var backupInitial by rememberSaveable{mutableStateOf("EXPORT")}
                LaunchedEffect(route){if(route=="home")homeDashboard.preset(7,false)}
                var tab by rememberSaveable{mutableStateOf("catalog")}
                var selected by rememberSaveable{mutableStateOf<String?>(null)}
                var merchantId by rememberSaveable{mutableStateOf("")}
                var standId by rememberSaveable{mutableStateOf("")}
                var planningStand by rememberSaveable{mutableStateOf("")}
                var planningReturn by rememberSaveable{mutableStateOf("planning")}
                fun planningHome(){planning.home();route="planning"}
                fun planningSelect(id:String){planningStand=id;planning.stand(id){route="replenish"}}
                fun planningPreview(r:com.printium.consign.domain.PlanRequest){planningReturn=route;planning.preview(r){route="planReview"}}
                var financeVisit by rememberSaveable{mutableStateOf("")}
                fun financeList(){finance.list();route="finance"}
                fun financeSelect(id:String){financeVisit=id;finance.select(id){closed->route=if(closed)"financeDetail" else "count"}}
                var page by rememberSaveable{mutableIntStateOf(0)}
                fun merchants(){operations.list();route="merchants"}
                fun merchant(id:String){merchantId=id;page=0;operations.merchant(id);route="merchant"}
                fun stand(id:String){standId=id;page=0;operations.stand(id);route="stand"}
                LaunchedEffect(Unit){
                    when(route){
                        "xmlImport"->if(xs.snapshot==null&&!xs.busy){route=xmlReturn;xml.discard()}
                        "merchants"->operations.list(os.filter)
                        "merchant","merchantEdit","newStand"->if(merchantId.isNotBlank() && os.merchant==null)operations.merchant(merchantId,page)
                        "stand","standEdit"->if(standId.isNotBlank() && os.stand==null)operations.stand(standId,page)
                        "delivery"->if(os.options.isEmpty())operations.deliveryOptions()
                        "finance"->finance.list(fs.filter)
                        "count","financeReview","financeDetail","payment","receipt"->if(financeVisit.isNotBlank()&&fs.draft==null&&fs.detail==null)financeSelect(financeVisit)
                        "planning","ranking","production","planHistory","planReview"->{planningHome()}
                        "replenish","rotation"->if(planningStand.isNotBlank())planningSelect(planningStand)else planningHome()
                        "agenda"->if(os.schedule.isEmpty())operations.schedule(page)
                    }
                }
                LaunchedEffect(selected){if(selected!=null && state.selectedId!=selected)model.select(requireNotNull(selected))}
                fun back(){if(route=="xmlImport"){xmlBack();return};if(!xs.busy&&!state.busy&&!os.busy&&!fs.busy&&!ps.busy&&!ds.busy&&!bs.busy&&!bs.recoveryRequired){model.clearMessage();route=when(route){"editor","stock"->"detail";"new","detail"->tab;"merchantEdit","newStand"->"merchant";"standEdit"->"stand";"financeReview"->"count";"payment","receipt"->"financeDetail";"count","financeDetail"->"finance";"planReview"->planningReturn;"reportPreview"->"reports";"restoreReview"->"backup";"ranking","replenish","rotation","production","planHistory"->"planning";else->"home"}}}
                LaunchedEffect(bs.recoveryRequired){if(bs.recoveryRequired&&!bs.busy){route="home";selected=null;merchantId="";standId="";planningStand="";financeVisit="";viewModelStore.clear();startup=false}}
                DisposableEffect(route){if(route in setOf("backup","restoreReview"))window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);onDispose{window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)}}
                BackHandler(route!="home"){if(!xs.busy&&!state.busy&&!os.busy&&!fs.busy&&!ps.busy&&!ds.busy&&!bs.busy&&!bs.recoveryRequired){if(route=="restoreReview")backup.discard{route="backup"}else back()}}
                val navigationEnabled=!xs.busy&&!state.busy&&!os.busy&&!fs.busy&&!ps.busy&&!ds.busy&&!bs.busy&&!bs.recoveryRequired
                fun navigate(destination:String){
                    if(!navigationEnabled)return
                    when(destination){
                        "home"->route="home"
                        "catalog","inventory"->{tab=destination;route=tab}
                        "merchants"->merchants()
                        "finance","sales"->financeList()
                        "planning"->planningHome()
                        "delivery"->{operations.deliveryOptions();route="delivery"}
                        "agenda"->{page=0;operations.schedule();route="agenda"}
                        "dashboard"->{dashboard.load();route="dashboard"}
                        "backup","restore"->{backupInitial=if(destination=="restore")"RESTORE" else "EXPORT";route="backup"}
                        "reports","settings"->route=destination
                    }
                }
                val roots=setOf("home","catalog","inventory","merchants","finance","planning","delivery","agenda","reports","dashboard","settings")
                SideEffect{
                    val bars=androidx.core.view.WindowCompat.getInsetsController(window,window.decorView)
                    bars.isAppearanceLightStatusBars=route !in roots
                    bars.isAppearanceLightNavigationBars=route !in roots
                }
                Column(Modifier.fillMaxSize().background(if(route in roots) PremiumDeep else PremiumIvory).safeDrawingPadding().imePadding()){
                    if(route!="home"&&route !in setOf("backup","restoreReview"))ConsigniumBrandHeader()
                    Box(Modifier.weight(1f).fillMaxWidth().background(if(route=="home"||route=="settings") LightCanvas else PremiumIvory)){
                        when(route){
                            "planning"->PlanningHomeScreen(ps,{planning.rank();route="ranking"},::planningSelect,{planning.productionProducts();route="production"},{planning.history();route="planHistory"},planning::home,planning::discard,{route="home"})
                            "ranking"->SalesRankingScreen(ps,{planning.rank(it)},planning::window,{planningHome()})
                            "xmlImport"->XmlImportScreen(xs,xml,::xmlBack,{id->stand(id)},{id->financeSelect(id)},{id,targets->planningStand=id;planning.stand(id){val cur=planning.state.value;planning.targets(cur.horizon,cur.buffer,targets);route="replenish"}})
                            "replenish"->ReplenishmentScreen(ps,planning::targets,::planningPreview,{route="rotation"},{planningHome()},{ps.snapshot?.let{openXml(XmlInventoryMode.REPLENISHMENT_PLAN,it.stand.id)}})
                            "rotation"->RotationScreen(ps,::planningPreview,{route="replenish"})
                            "production"->ProductionPlanScreen(ps,planning::production,planning::home,::planningPreview,{planningHome()})
                            "planReview"->ps.preview?.let{p->PlanningReviewScreen(p,ps.busy,ps.message,{planning.confirm(p){route="planHistory"}},{planning.preview(p.request){}},{route=planningReturn})}?:Text("Revise novamente o planejamento.")
                            "planHistory"->PlanningHistoryScreen(ps,planning::historyDetail,planning::history,{planningHome()})
                            "finance"->SettlementListScreen(fs,finance::list,::financeSelect,finance::discardPending,{route="home"})
                            "count"->fs.draft?.let{d->CountEditorScreen(d,fs.busy,fs.message,{e,t->finance.save(d,e,t)},{finance.review(d.visit.id){route="financeReview"}},{finance.refresh(d,it)},{financeList()},{openXml(XmlInventoryMode.COUNT_REVIEW,d.stand.id,d.visit.id)})}?:CircularProgressIndicator()
                            "financeReview"->fs.preview?.let{v->SettlementReviewScreen(v,fs.busy,fs.message,{finance.close(v){route="financeDetail"}},{financeSelect(v.draft.visit.id)})}?:CircularProgressIndicator()
                            "financeDetail"->fs.detail?.let{d->SettlementDetailScreen(d,fs.busy,fs.message,{route="payment"},{id,r->finance.reverse(d,id,r)},{yes,r->finance.cancel(d,yes,r)},{finance.receipt(d.settlement.id){route="receipt"}},{finance.detail(d.settlement.id)},{financeList()})}?:CircularProgressIndicator()
                            "payment"->fs.detail?.let{d->PaymentEditorScreen(d,fs.busy,fs.message,{a,m,r,x->finance.pay(d,a,m,r,x){route="financeDetail"}},{route="financeDetail"})}?:CircularProgressIndicator()
                            "receipt"->fs.receipt?.let{r->ReceiptScreen(r,fs.busy,fs.message,{finance.export(r,it)},{route="financeDetail"})}?:CircularProgressIndicator()
                            "merchants"->MerchantListScreen(os,operations::list,::merchant,{operations.clear();route="newMerchant"})
                            "newMerchant"->MerchantEditorScreen(null,os.busy,os.message,{d->operations.saveMerchant(null,d){merchants()}},{merchants()})
                            "merchant"->MerchantDetailScreen(os,{operations.clear();route="merchantEdit"},{active->os.merchant?.let{operations.merchantActive(it,active)}},{operations.clear();route="newStand"},::stand,{merchants()},{page++;operations.merchant(merchantId,page)},{page=maxOf(0,page-1);operations.merchant(merchantId,page)})
                            "merchantEdit"->os.merchant?.let{m->val frozen=rememberSaveable(m.id,saver=listSaver<Merchant,Any>(save={listOf(it.id,it.name,it.contact,it.address,it.commissionBps,it.visitDay,it.active)},restore={Merchant(it[0] as String,it[1] as String,it[2] as String,it[3] as String,it[4] as Int,it[5] as Int,it[6] as Boolean)})){m};MerchantEditorScreen(frozen,os.busy,os.message,{d->operations.saveMerchant(frozen,d){merchant(frozen.id)}},{merchant(frozen.id)})}?:CircularProgressIndicator()
                            "newStand"->StandEditorScreen(null,os.busy,os.message,{d->operations.saveStand(merchantId,null,d){merchant(merchantId)}},{merchant(merchantId)})
                            "stand"->StandDetailScreen(os,{operations.clear();route="standEdit"},{active->os.stand?.let{operations.standActive(it,active)}},{a,b->os.stand?.let{operations.open(it,a,b)}},operations::cancel,operations::refresh,{os.stand?.let{merchant(it.merchantId)}?:merchants()},{page++;operations.stand(standId,page)},{page=maxOf(0,page-1);operations.stand(standId,page)},::financeSelect,::planningSelect,{os.stand?.let{openXml(XmlInventoryMode.INITIAL_INVENTORY,it.id)}})
                            "standEdit"->os.stand?.let{s->val frozen=rememberSaveable(s.id,saver=listSaver<Stand,Any>(save={listOf(it.id,it.merchantId,it.normalizedCode,it.capacity,it.installedDate,it.active)},restore={Stand(it[0] as String,it[1] as String,it[2] as String,it[3] as Long,it[4] as String,it[5] as Boolean)})){s};StandEditorScreen(frozen,os.busy,os.message,{d->operations.saveStand(frozen.merchantId,frozen,d){stand(frozen.id)}},{stand(frozen.id)})}?:CircularProgressIndicator()
                            "delivery"->DeliveryScreen(os,{a,b->operations.preview(a,b)},{p,l,r->operations.deliver(p,l,r){route="home"}},{route="home"},operations::deliveryOptions,operations::preview)
                            "agenda"->VisitScheduleScreen(os,::stand,{route="home"},{page++;operations.schedule(page)},{page=maxOf(0,page-1);operations.schedule(page)})
                            "home"->PremiumHomeScreen(premiumHomeModel(hs),navigationEnabled,::navigate,{homeDashboard.preset(7,false)})
                            "dashboard"->DashboardScreen(ds,{dashboard.load(it)},dashboard::preset,{navigate("reports")},{navigate("backup")},false)
                            "settings"->PremiumSettingsScreen(navigationEnabled,::navigate)
                            "reports"->ReportsScreen(ds,{k,f,p->dashboard.report(k,f,p){route="reportPreview"}},{route="home"})
                            "reportPreview"->ds.report?.let{r->ReportPreviewScreen(r,ds.busy,ds.message,{u,f->dashboard.export(r,u,f)},{route="reports"})}?:Text("Gere uma nova prévia.")
                            "backup"->BackupScreen(bs,backup::export,backup::verify,{u,p->backup.inspect(u,p){route="restoreReview"}},{dashboard.load();route="home"},backupInitial)
                            "restoreReview"->RestoreReviewScreen(bs,backup::safety,{phrase->backup.restore(phrase){
                                route="home";selected=null;merchantId="";standId="";planningStand="";financeVisit="";viewModelStore.clear();recreate()
                            }},{backup.discard{route="backup"}})
                            "catalog","inventory"->CatalogScreen(state,model::filter,{id->selected=id;model.select(id);route="detail"},{model.clearMessage();route="new"},route=="inventory",{openXml(XmlInventoryMode.INITIAL_INVENTORY)})
                            "new"->ProductEditorScreen(null,state.busy,state.message,{input,uri,remove->model.save(null,input,uri,remove){route=tab}},{back()})
                            "editor"->state.product?.let{p->
                                // Freeze the expected revision throughout the editor lifetime, including recreation.
                                val revision=rememberSaveable(p.id){p.catalogRevision}
                                val baseline=remember(p.id){p.copy(catalogRevision=revision)}
                                ProductEditorScreen(baseline,state.busy,state.message,{input,uri,remove->model.save(baseline,input,uri,remove){route="detail"}},{back()})
                            }?:CircularProgressIndicator()
                            "detail"->ProductDetailScreen(state,model.photos,{model.clearMessage();route="editor"},{back()},model::activate,{f->selected?.let{model.select(it,f)}},{model.clearMessage();route="stock"})
                            "stock"->state.product?.let{p->InventoryScreen(p,state.balances.firstOrNull{it.locationId==CoreRepository.CENTRAL}?.qty?:0,state.busy,state.message,{model.produce(p,it)},{a,b,c->model.reconcile(p,a,b,c)},{back()})}?:CircularProgressIndicator()
                        }
                    }
                    if(route in roots)PremiumBottomNavigation(route,navigationEnabled,::navigate)
                }
            }
        }
    }
}
