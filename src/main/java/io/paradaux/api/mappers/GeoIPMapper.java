package io.paradaux.api.mappers;

import io.paradaux.api.models.geoip.ASN;
import io.paradaux.api.models.geoip.ASNBlock;
import io.paradaux.api.models.geoip.CityBlock;
import io.paradaux.api.models.geoip.CityBlockRow;
import io.paradaux.api.models.geoip.IPLocation;
import io.paradaux.api.models.geoip.lookup.AsnInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GeoIPMapper {
    void insertLocations(List<IPLocation> locations);

    void insertASNs(List<ASN> asns);

    void insertCityBlocks(List<CityBlock> cityBlocks);

    void insertASNBlocks(List<ASNBlock> asnBlocks);

    /** Most specific city block containing the address, or null. */
    CityBlockRow findCityBlock(String ipAddress);

    /** Most specific ASN block containing the address, or null. */
    AsnInfo findAsnBlock(String ipAddress);

    /** City blocks overlapping the CIDR range, ordered by network. */
    List<CityBlockRow> findCityBlocksOverlapping(@Param("cidr") String cidr, @Param("limit") int limit);

    /** ASN blocks overlapping the CIDR range, ordered by network. */
    List<AsnInfo> findAsnBlocksOverlapping(@Param("cidr") String cidr, @Param("limit") int limit);

    void deleteAllBlocks();
}
