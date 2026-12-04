package model;

/** 鱼类资料。文件使用标准八列，版本号用于协作提交。 */
public class FishRecord {
    private String id;
    private String nameCn;
    private String scientificName;
    private String family;
    private String habitat;
    private Double maxLengthCm;
    private String sourceRef;
    private String description;
    private int version;

    public String getId() {
        return id;
    }

    /** 新增时设置编号，修改已有记录须保持编号不变。 */
    public void setId(String id) {
        this.id = id;
    }

    public String getNameCn() {
        return nameCn;
    }

    public void setNameCn(String nameCn) {
        this.nameCn = nameCn;
    }

    public String getScientificName() {
        return scientificName;
    }

    public void setScientificName(String scientificName) {
        this.scientificName = scientificName;
    }

    public String getFamily() {
        return family;
    }

    public void setFamily(String family) {
        this.family = family;
    }

    public String getHabitat() {
        return habitat;
    }

    public void setHabitat(String habitat) {
        this.habitat = habitat;
    }

    /** 未知体长返回 null。 */
    public Double getMaxLengthCm() {
        return maxLengthCm;
    }

    public void setMaxLengthCm(Double maxLengthCm) {
        this.maxLengthCm = maxLengthCm;
    }

    public String getSourceRef() {
        return sourceRef;
    }

    public void setSourceRef(String sourceRef) {
        this.sourceRef = sourceRef;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getVersion() {
        return version;
    }

    /** 协作版本由服务端维护，界面提交时沿用读取到的版本。 */
    public void setVersion(int version) {
        this.version = version;
    }

    /** 为编辑表单创建独立草稿，保留编号和版本。 */
    public FishRecord copy() {
        FishRecord draft = new FishRecord();
        draft.id = id;
        draft.nameCn = nameCn;
        draft.scientificName = scientificName;
        draft.family = family;
        draft.habitat = habitat;
        draft.maxLengthCm = maxLengthCm;
        draft.sourceRef = sourceRef;
        draft.description = description;
        draft.version = version;
        return draft;
    }
}
